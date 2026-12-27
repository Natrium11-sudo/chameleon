package de.jonte.chameleon.device

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import de.jonte.chameleon.protocol.DeviceModel
import de.jonte.chameleon.protocol.DisconnectAware
import de.jonte.chameleon.protocol.Transport
import de.jonte.chameleon.protocol.WriteChannel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.UUID

object BleUuids {
    val NUS_SERVICE: UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    val NUS_RX: UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
    val NUS_TX: UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
    val DFU_SERVICE: UUID = UUID.fromString("0000FE59-0000-1000-8000-00805F9B34FB")
    val DFU_CONTROL: UUID = UUID.fromString("8EC90001-F315-4F60-9FB8-838830DAEA50")
    val DFU_FIRMWARE: UUID = UUID.fromString("8EC90002-F315-4F60-9FB8-838830DAEA50")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
}

object BlePermissions {
    fun required(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun granted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}

fun bleTargetFromName(name: String, address: String, rssi: Int?): DeviceTarget? {
    val trimmed = name.trim()
    return when {
        trimmed.startsWith("ChameleonUltra", ignoreCase = true) ->
            DeviceTarget(address, trimmed, LinkType.BLE, DeviceModel.ULTRA, dfu = false, rssi = rssi)
        trimmed.startsWith("ChameleonLite", ignoreCase = true) ->
            DeviceTarget(address, trimmed, LinkType.BLE, DeviceModel.LITE, dfu = false, rssi = rssi)
        trimmed.startsWith("CU-", ignoreCase = true) ->
            DeviceTarget(address, trimmed, LinkType.BLE, DeviceModel.ULTRA, dfu = true, rssi = rssi)
        trimmed.startsWith("CL-", ignoreCase = true) ->
            DeviceTarget(address, trimmed, LinkType.BLE, DeviceModel.LITE, dfu = true, rssi = rssi)
        else -> null
    }
}

class BleScanner(private val context: Context) {
    private val adapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private var callback: ScanCallback? = null

    @SuppressLint("MissingPermission")
    fun start(onFound: (DeviceTarget) -> Unit, onError: (ScanError) -> Unit) {
        stop()
        if (!BlePermissions.granted(context)) {
            onError(ScanError.PERMISSION_MISSING)
            return
        }
        val ad = adapter
        if (ad == null || !ad.isEnabled) {
            onError(ScanError.BLUETOOTH_OFF)
            return
        }
        val scanner = try {
            ad.bluetoothLeScanner
        } catch (e: SecurityException) {
            onError(ScanError.PERMISSION_MISSING)
            return
        }
        if (scanner == null) {
            onError(ScanError.BLUETOOTH_OFF)
            return
        }
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.scanRecord?.deviceName ?: runCatching { result.device.name }.getOrNull() ?: return
                val target = bleTargetFromName(name, result.device.address, result.rssi) ?: return
                onFound(target)
            }

            override fun onScanFailed(errorCode: Int) {
                onError(ScanError.FAILED)
            }
        }
        callback = cb
        try {
            val filters = listOf(
                ScanFilter.Builder().setServiceUuid(ParcelUuid(BleUuids.NUS_SERVICE)).build(),
                ScanFilter.Builder().setServiceUuid(ParcelUuid(BleUuids.DFU_SERVICE)).build()
            )
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            scanner.startScan(filters, settings, cb)
        } catch (e: SecurityException) {
            onError(ScanError.PERMISSION_MISSING)
        } catch (e: Exception) {
            onError(ScanError.FAILED)
        }
    }

    fun stop() {
        val cb = callback ?: return
        callback = null
        try {
            if (BlePermissions.granted(context)) adapter?.bluetoothLeScanner?.stopScan(cb)
        } catch (_: Exception) {
        }
    }
}

/**
 * BLE GATT transport: Nordic UART Service for the normal protocol, DFU
 * service for firmware updates. Incoming notifications go to the listener.
 */
class BleTransport(
    private val context: Context,
    private val device: BluetoothDevice,
    val dfu: Boolean
) : Transport, DisconnectAware {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()
    private var gatt: BluetoothGatt? = null
    private var commandChar: BluetoothGattCharacteristic? = null
    private var firmwareChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    private var ready: kotlinx.coroutines.CancellableContinuation<Boolean>? = null
    private var writeDone: CompletableDeferred<Boolean>? = null

    @Volatile
    private var listener: ((ByteArray) -> Unit)? = null

    @Volatile
    override var isConnected: Boolean = false
        private set

    @Volatile
    var mtu: Int = 23
        private set

    @Volatile
    override var onDisconnected: (() -> Unit)? = null

    override fun setListener(listener: ((ByteArray) -> Unit)?) {
        this.listener = listener
    }

    @SuppressLint("MissingPermission")
    suspend fun open(timeoutMs: Long = 12000): Boolean {
        val result = withTimeoutOrNull(timeoutMs) {
            kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { cont ->
                ready = cont
                cont.invokeOnCancellation {
                    scope.launch { closeInternal(notify = false) }
                }
                try {
                    gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
                    if (gatt == null) finish(false)
                } catch (e: SecurityException) {
                    finish(false)
                } catch (e: Exception) {
                    finish(false)
                }
            }
        }
        if (result != true) {
            closeInternal(notify = false)
            return false
        }
        return true
    }

    private fun finish(ok: Boolean) {
        val cont = ready
        ready = null
        if (cont != null && cont.isActive) cont.resumeWith(Result.success(ok))
    }

    private val callback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                try {
                    g.discoverServices()
                } catch (e: Exception) {
                    finish(false)
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val wasConnected = isConnected
                isConnected = false
                finish(false)
                if (wasConnected) {
                    closeInternal(notify = false)
                    onDisconnected?.invoke()
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                finish(false)
                return
            }
            val service = g.getService(if (dfu) BleUuids.DFU_SERVICE else BleUuids.NUS_SERVICE)
            if (service == null) {
                finish(false)
                return
            }
            if (dfu) {
                commandChar = service.getCharacteristic(BleUuids.DFU_CONTROL)
                firmwareChar = service.getCharacteristic(BleUuids.DFU_FIRMWARE)
                notifyChar = commandChar
            } else {
                commandChar = service.getCharacteristic(BleUuids.NUS_RX)
                notifyChar = service.getCharacteristic(BleUuids.NUS_TX)
            }
            if (commandChar == null || notifyChar == null) {
                finish(false)
                return
            }
            val notify = notifyChar
            scope.launch {
                try {
                    g.setCharacteristicNotification(notify!!, true)
                    val cccd = notify.getDescriptor(BleUuids.CCCD)
                    if (cccd != null) {
                        @Suppress("DEPRECATION")
                        run {
                            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            g.writeDescriptor(cccd)
                        }
                    }
                    delay(300)
                    try {
                        g.requestMtu(247)
                    } catch (_: Exception) {
                    }
                    delay(200)
                    isConnected = true
                    finish(true)
                } catch (e: Exception) {
                    finish(false)
                }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) this@BleTransport.mtu = mtu
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                val value = characteristic.value ?: return
                listener?.invoke(value.copyOf())
            }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            listener?.invoke(value.copyOf())
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            val d = writeDone
            if (d != null && !d.isCompleted) d.complete(status == BluetoothGatt.GATT_SUCCESS)
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun write(data: ByteArray, channel: WriteChannel) {
        writeLock.withLock {
            val g = gatt
            val ch = if (channel == WriteChannel.FIRMWARE) firmwareChar else commandChar
            if (!isConnected || g == null || ch == null) throw IOException("BLE not connected")
            val chunkSize = maxOf(20, mtu - 3)
            var i = 0
            while (i < data.size) {
                val part = data.copyOfRange(i, minOf(i + chunkSize, data.size))
                val noResponse = dfu || channel == WriteChannel.FIRMWARE
                val done = if (noResponse) null else CompletableDeferred<Boolean>()
                writeDone = done
                try {
                    @Suppress("DEPRECATION")
                    run {
                        ch.writeType = if (noResponse) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        ch.value = part
                        if (!g.writeCharacteristic(ch)) throw IOException("BLE write failed")
                    }
                } catch (e: SecurityException) {
                    throw IOException("BLE permission missing")
                }
                if (done != null) {
                    val ok = withTimeoutOrNull(4000) { done.await() }
                    if (ok != true) throw IOException("BLE write failed")
                } else {
                    delay(5)
                }
                i += part.size
            }
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun close() {
        closeInternal(notify = true)
    }

    @SuppressLint("MissingPermission")
    private fun closeInternal(notify: Boolean) {
        val wasConnected = isConnected
        isConnected = false
        val g = gatt
        gatt = null
        commandChar = null
        firmwareChar = null
        notifyChar = null
        try {
            g?.disconnect()
            g?.close()
        } catch (_: Exception) {
        }
        if (notify && wasConnected) onDisconnected?.invoke()
    }
}
