package de.jonte.chameleon.device

import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import de.jonte.chameleon.protocol.Transport
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Android implementation of the platform device access (USB OTG + BLE). */
class AndroidDevicePlatform(private val context: Context) : DevicePlatform {
    private val bleScanner = BleScanner(context)
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private var usbById: Map<String, UsbDevice> = emptyMap()

    override fun listUsbDevices(): List<DeviceTarget> {
        val found = UsbScanner.candidates(context)
        usbById = found.associate { it.first.id to it.second }
        return found.map { it.first }
    }

    override fun startBleScan(onFound: (DeviceTarget) -> Unit, onError: (ScanError) -> Unit) {
        bleScanner.start(onFound, onError)
    }

    override fun stopBleScan() {
        bleScanner.stop()
    }

    override suspend fun openTransport(target: DeviceTarget): Transport {
        if (target.link == LinkType.USB) {
            val device = usbById[target.id]
                ?: UsbScanner.candidates(context).firstOrNull { it.first.id == target.id }?.second
                ?: throw ConnectException(ConnectionError.USB_OPEN_FAILED)
            val manager = usbManager ?: throw ConnectException(ConnectionError.USB_OPEN_FAILED)
            if (!manager.hasPermission(device)) {
                val granted = requestUsbPermission(device)
                if (!granted) throw ConnectException(ConnectionError.USB_PERMISSION_DENIED)
            }
            val usb = UsbCdcTransport(context, device)
            if (!usb.open()) throw ConnectException(ConnectionError.USB_OPEN_FAILED)
            return usb
        }
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: throw ConnectException(ConnectionError.BLE_CONNECT_FAILED)
        if (!BlePermissions.granted(context)) throw ConnectException(ConnectionError.BLE_CONNECT_FAILED)
        val device = try {
            adapter.getRemoteDevice(target.id)
        } catch (e: Exception) {
            throw ConnectException(ConnectionError.BLE_CONNECT_FAILED)
        }
        val ble = BleTransport(context, device, target.dfu)
        if (!ble.open()) throw ConnectException(ConnectionError.BLE_CONNECT_FAILED)
        return ble
    }

    private suspend fun requestUsbPermission(device: UsbDevice): Boolean {
        val manager = usbManager ?: return false
        return suspendCancellableCoroutine { cont ->
            val action = "${context.packageName}.USB_PERMISSION"
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    try {
                        context.unregisterReceiver(this)
                    } catch (_: Exception) {
                    }
                    if (cont.isActive) cont.resume(manager.hasPermission(device))
                }
            }
            val filter = IntentFilter(action)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    context.registerReceiver(receiver, filter)
                }
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(false)
                return@suspendCancellableCoroutine
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val intent = Intent(action).setPackage(context.packageName)
            val pending = PendingIntent.getBroadcast(context, 0, intent, flags)
            try {
                manager.requestPermission(device, pending)
            } catch (e: Exception) {
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Exception) {
                }
                if (cont.isActive) cont.resume(false)
            }
            cont.invokeOnCancellation {
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Exception) {
                }
            }
        }
    }
}
