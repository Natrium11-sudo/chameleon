package de.jonte.chameleon.device

import de.jonte.chameleon.protocol.ChameleonClient
import de.jonte.chameleon.protocol.ChameleonException
import de.jonte.chameleon.protocol.DeviceDisconnectedException
import de.jonte.chameleon.protocol.DeviceModel
import de.jonte.chameleon.protocol.DisconnectAware
import de.jonte.chameleon.protocol.Transport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ConnectException(val reason: ConnectionError) : Exception(reason.name)

/**
 * Platform part of the device access: listing devices, BLE scanning and
 * opening a transport. The Android implementation lives in [AndroidDevicePlatform],
 * tests use a fake.
 */
interface DevicePlatform {
    fun listUsbDevices(): List<DeviceTarget>
    fun startBleScan(onFound: (DeviceTarget) -> Unit, onError: (ScanError) -> Unit)
    fun stopBleScan()
    /** Opens a transport for the target or throws [ConnectException]. */
    suspend fun openTransport(target: DeviceTarget): Transport
}

/**
 * Owns the connection to the Chameleon: scanning, connecting, device info,
 * slot state and clean teardown on any error.
 */
class DeviceManager(
    private val platform: DevicePlatform,
    scope: CoroutineScope? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val scope = scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connectLock = Mutex()
    private var scanJob: Job? = null

    val state = MutableStateFlow<DeviceState>(DeviceState.Disconnected)
    val info = MutableStateFlow<DeviceInfo?>(null)
    val slots = MutableStateFlow<List<SlotState>>(emptyList())
    val bleResults = MutableStateFlow<List<DeviceTarget>>(emptyList())
    val usbResults = MutableStateFlow<List<DeviceTarget>>(emptyList())
    val scanning = MutableStateFlow(false)
    val scanError = MutableStateFlow<ScanError?>(null)

    @Volatile
    var client: ChameleonClient? = null
        private set

    @Volatile
    var transport: Transport? = null
        private set

    @Volatile
    var isBle: Boolean = false
        private set

    @Volatile
    var dfu: Boolean = false
        private set

    val isConnected: Boolean
        get() = state.value is DeviceState.Connected

    fun clientOrNull(): ChameleonClient? = if (dfu) null else client

    fun requireClient(): ChameleonClient =
        client ?: throw DeviceDisconnectedException("Not connected")

    // --------------------------------------------------------------- scanning

    fun refreshUsb() {
        usbResults.value = runCatching { platform.listUsbDevices() }.getOrDefault(emptyList())
    }

    fun startScan() {
        scanError.value = null
        bleResults.value = emptyList()
        refreshUsb()
        scanning.value = true
        scanJob?.cancel()
        platform.startBleScan(
            onFound = { target ->
                scope.launch {
                    val current = bleResults.value
                    val existing = current.firstOrNull { it.id == target.id }
                    bleResults.value = if (existing != null) {
                        current.map { if (it.id == target.id) target else it }
                    } else {
                        (current + target).sortedByDescending { it.rssi ?: -127 }
                    }
                }
            },
            onError = { err -> scanError.value = err }
        )
        scanJob = scope.launch {
            delay(4000)
            stopScan()
        }
    }

    fun stopScan() {
        platform.stopBleScan()
        scanning.value = false
        scanJob?.cancel()
        scanJob = null
    }

    // -------------------------------------------------------------- connecting

    suspend fun connect(target: DeviceTarget) {
        connectLock.withLock {
            forceDisconnect()
            state.value = DeviceState.Connecting(target)
            try {
                val t = withContext(ioDispatcher) { platform.openTransport(target) }
                transport = t
                isBle = target.link == LinkType.BLE
                dfu = target.dfu
                if (target.dfu) {
                    info.value = DeviceInfo(
                        model = target.model ?: DeviceModel.ULTRA,
                        isBle = isBle,
                        dfu = true,
                        targetName = target.name
                    )
                    state.value = DeviceState.Connected(target, dfu = true)
                    stopScan()
                    return
                }
                val c = ChameleonClient(t)
                client = c
                (t as? DisconnectAware)?.onDisconnected = { handleConnectionLost() }
                val deviceInfo = try {
                    queryInitialInfo(c, target)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    throw ConnectException(ConnectionError.NOT_A_CHAMELEON)
                }
                info.value = deviceInfo
                state.value = DeviceState.Connected(target, dfu = false)
                stopScan()
                try {
                    refreshSlots()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            } catch (e: ConnectException) {
                cleanupTransports()
                info.value = null
                slots.value = emptyList()
                state.value = DeviceState.Error(e.reason)
            } catch (e: CancellationException) {
                cleanupTransports()
                info.value = null
                slots.value = emptyList()
                state.value = DeviceState.Disconnected
                throw e
            } catch (e: Exception) {
                cleanupTransports()
                info.value = null
                slots.value = emptyList()
                state.value = DeviceState.Error(ConnectionError.UNKNOWN)
            }
        }
    }

    private suspend fun queryInitialInfo(c: ChameleonClient, target: DeviceTarget): DeviceInfo {
        val fw = c.getFirmwareVersion()
        val model = try {
            c.getDeviceModel()
        } catch (e: ChameleonException) {
            target.model ?: DeviceModel.ULTRA
        }
        val chipId = try {
            c.getChipId()
        } catch (e: ChameleonException) {
            ""
        }
        val bleAddress = try {
            c.getBleAddress()
        } catch (e: ChameleonException) {
            ""
        }
        val battery = try {
            c.getBattery()
        } catch (e: ChameleonException) {
            null
        }
        val readerMode = try {
            c.isReaderMode()
        } catch (e: ChameleonException) {
            true
        }
        return DeviceInfo(
            model = model,
            firmware = fw,
            battery = battery,
            chipId = chipId,
            bleAddress = bleAddress,
            readerMode = readerMode,
            isBle = target.link == LinkType.BLE,
            dfu = false,
            targetName = target.name
        )
    }

    // --------------------------------------------------------------- refreshing

    suspend fun refreshInfo() {
        val c = client ?: return
        val old = info.value ?: return
        val battery = try {
            c.getBattery()
        } catch (e: DeviceDisconnectedException) {
            throw e
        } catch (e: ChameleonException) {
            old.battery
        }
        val reader = try {
            c.isReaderMode()
        } catch (e: DeviceDisconnectedException) {
            throw e
        } catch (e: ChameleonException) {
            old.readerMode
        }
        info.value = old.copy(battery = battery, readerMode = reader)
    }

    suspend fun refreshSlots() {
        val c = client ?: return
        val types = c.getSlotTypes()
        val enabled = c.getEnabledSlots()
        val names = c.getSlotNames()
        val active = try {
            c.getActiveSlot()
        } catch (e: ChameleonException) {
            0
        }
        slots.value = (0 until 8).map { i ->
            SlotState(
                index = i,
                hfType = types[i].first,
                lfType = types[i].second,
                hfEnabled = enabled[i].first,
                lfEnabled = enabled[i].second,
                hfName = names[i].first,
                lfName = names[i].second,
                active = i == active
            )
        }
    }

    // -------------------------------------------------------------- disconnecting

    suspend fun disconnect() {
        connectLock.withLock {
            forceDisconnect()
        }
    }

    fun clearConnectionError() {
        if (state.value is DeviceState.Error) state.value = DeviceState.Disconnected
    }

    private suspend fun forceDisconnect() {
        if (state.value !is DeviceState.Disconnected) {
            state.value = DeviceState.Disconnected
        }
        cleanupTransports()
        info.value = null
        slots.value = emptyList()
    }

    private suspend fun cleanupTransports() {
        val c = client
        client = null
        try {
            c?.onDisconnected()
        } catch (_: Exception) {
        }
        val t = transport
        transport = null
        dfu = false
        try {
            t?.close()
        } catch (_: Exception) {
        }
    }

    private fun handleConnectionLost() {
        scope.launch {
            connectLock.withLock {
                if (state.value is DeviceState.Connected || state.value is DeviceState.Connecting) {
                    forceDisconnect()
                }
            }
        }
    }

    /** Marks the connection as lost after a failed command. */
    suspend fun markLost() {
        connectLock.withLock { forceDisconnect() }
    }
}
