package de.jonte.chameleon.device

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import de.jonte.chameleon.protocol.DeviceModel
import de.jonte.chameleon.protocol.DisconnectAware
import de.jonte.chameleon.protocol.Transport
import de.jonte.chameleon.protocol.WriteChannel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** Lists USB devices that look like a Chameleon (CDC ACM serial). */
object UsbScanner {
    private const val NORDIC_DFU_VID = 0x1915

    fun candidates(context: Context): List<Pair<DeviceTarget, UsbDevice>> {
        val manager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        val out = ArrayList<Pair<DeviceTarget, UsbDevice>>()
        for (device in manager.deviceList.values) {
            var hasCdcData = false
            for (i in 0 until device.interfaceCount) {
                if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_CDC_DATA) hasCdcData = true
            }
            if (!hasCdcData && device.vendorId != NORDIC_DFU_VID) continue
            val name = runCatching { device.productName }.getOrNull()
                ?: runCatching { device.manufacturerName }.getOrNull()
                ?: "USB"
            val dfu = device.vendorId == NORDIC_DFU_VID || name.contains("DFU", ignoreCase = true) ||
                name.contains("Bootloader", ignoreCase = true)
            val model = when {
                name.contains("Ultra", ignoreCase = true) -> DeviceModel.ULTRA
                name.contains("Lite", ignoreCase = true) -> DeviceModel.LITE
                else -> null
            }
            val target = DeviceTarget(
                id = device.deviceName,
                name = name,
                link = LinkType.USB,
                model = model,
                dfu = dfu
            )
            out.add(target to device)
        }
        return out
    }
}

/**
 * Minimal CDC-ACM serial transport for USB OTG. Sends bytes over the bulk
 * endpoints and delivers received bytes to the protocol client.
 */
class UsbCdcTransport(
    private val context: Context,
    val device: UsbDevice
) : Transport, DisconnectAware {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val writeLock = Mutex()
    private val stop = AtomicBoolean(false)
    private var connection: UsbDeviceConnection? = null
    private var dataInterface: UsbInterface? = null
    private var controlInterface: UsbInterface? = null
    private var epIn: UsbEndpoint? = null
    private var epOut: UsbEndpoint? = null
    private var readThread: Thread? = null

    @Volatile
    private var listener: ((ByteArray) -> Unit)? = null

    @Volatile
    override var isConnected: Boolean = false
        private set

    @Volatile
    override var onDisconnected: (() -> Unit)? = null

    override fun setListener(listener: ((ByteArray) -> Unit)?) {
        this.listener = listener
    }

    fun open(): Boolean {
        val conn = usbManager.openDevice(device) ?: return false
        var data: UsbInterface? = null
        var control: UsbInterface? = null
        for (i in 0 until device.interfaceCount) {
            val itf = device.getInterface(i)
            when (itf.interfaceClass) {
                UsbConstants.USB_CLASS_CDC_DATA -> data = itf
                UsbConstants.USB_CLASS_COMM -> control = itf
            }
        }
        if (data == null) {
            conn.close()
            return false
        }
        if (!conn.claimInterface(data, true)) {
            conn.close()
            return false
        }
        control?.let { conn.claimInterface(it, true) }
        for (i in 0 until data.endpointCount) {
            val ep = data.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                if (ep.direction == UsbConstants.USB_DIR_IN) epIn = ep else epOut = ep
            }
        }
        if (epIn == null || epOut == null) {
            conn.releaseInterface(data)
            conn.close()
            return false
        }
        dataInterface = data
        controlInterface = control
        val index = control?.id ?: data.id
        // Line coding: 115200 baud, 1 stop bit, no parity, 8 data bits.
        val lineCoding = byteArrayOf(0x00, 0xC2.toByte(), 0x01, 0x00, 0x00, 0x00, 0x08)
        conn.controlTransfer(0x21, 0x20, 0, index, lineCoding, lineCoding.size, 200)
        // DTR + RTS
        conn.controlTransfer(0x21, 0x22, 0x03, index, null, 0, 200)
        connection = conn
        stop.set(false)
        isConnected = true
        readThread = Thread({ readLoop() }, "usb-cdc-read").apply {
            isDaemon = true
            start()
        }
        return true
    }

    private fun readLoop() {
        val buf = ByteArray(4096)
        var errors = 0
        while (!stop.get() && isConnected) {
            val conn = connection ?: break
            val ep = epIn ?: break
            val n = try {
                conn.bulkTransfer(ep, buf, buf.size, 200)
            } catch (e: Exception) {
                -1
            }
            if (n > 0) {
                errors = 0
                listener?.invoke(buf.copyOf(n))
            } else if (n < 0) {
                errors++
                if (errors >= 15 && !usbManager.deviceList.containsKey(device.deviceName)) {
                    shutdown()
                    onDisconnected?.invoke()
                    break
                }
            }
        }
    }

    override suspend fun write(data: ByteArray, channel: WriteChannel) {
        writeLock.withLock {
            val conn = connection
            val ep = epOut
            if (!isConnected || conn == null || ep == null) throw IOException("USB not connected")
            var offset = 0
            while (offset < data.size) {
                val part = data.copyOfRange(offset, minOf(offset + 16384, data.size))
                val n = conn.bulkTransfer(ep, part, part.size, 3000)
                if (n < 0) throw IOException("USB write failed")
                offset += part.size
            }
        }
    }

    override suspend fun close() {
        shutdown()
    }

    private fun shutdown() {
        if (!isConnected && connection == null) return
        stop.set(true)
        isConnected = false
        val conn = connection
        connection = null
        try {
            readThread?.join(400)
        } catch (_: InterruptedException) {
        }
        readThread = null
        try {
            dataInterface?.let { conn?.releaseInterface(it) }
            controlInterface?.let { conn?.releaseInterface(it) }
        } catch (_: Exception) {
        }
        try {
            conn?.close()
        } catch (_: Exception) {
        }
        dataInterface = null
        controlInterface = null
        epIn = null
        epOut = null
    }
}
