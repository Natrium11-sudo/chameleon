package de.jonte.chameleon.protocol

import kotlinx.coroutines.delay

enum class WriteChannel { COMMAND, FIRMWARE }

/** Transport that can notify a connection loss. */
interface DisconnectAware {
    var onDisconnected: (() -> Unit)?
}

/**
 * Byte transport to the device. Implemented for USB serial and BLE on Android.
 * The protocol module only depends on this interface.
 */
interface Transport {
    val isConnected: Boolean

    /** Writes bytes. COMMAND = normal protocol; FIRMWARE = DFU data characteristic (BLE). */
    suspend fun write(data: ByteArray, channel: WriteChannel = WriteChannel.COMMAND)

    /** Registers the single receiver for incoming bytes. */
    fun setListener(listener: ((ByteArray) -> Unit)?)

    suspend fun close()
}

/**
 * Small helper for the fake transport. Usable from tests and previews.
 */
class FakeTransport(
    override var isConnected: Boolean = true,
    /** Handler that receives written bytes and returns bytes to send back. */
    var handler: (suspend (ByteArray) -> ByteArray?)? = null,
    var onWrite: (suspend (ByteArray) -> Unit)? = null
) : Transport {
    private var listener: ((ByteArray) -> Unit)? = null
    val written = mutableListOf<ByteArray>()

    override suspend fun write(data: ByteArray, channel: WriteChannel) {
        written.add(data)
        onWrite?.invoke(data)
        handler?.invoke(data)?.let { listener?.invoke(it) }
    }

    override fun setListener(listener: ((ByteArray) -> Unit)?) {
        this.listener = listener
    }

    override suspend fun close() {
        isConnected = false
        listener = null
    }

    fun inject(data: ByteArray) {
        listener?.invoke(data)
    }

    /** Simulates a disconnect: fails pending commands through the listener. */
    fun dropConnection() {
        isConnected = false
    }
}

/** Used by DFU tests to answer without a real device. */
class FakeDfuTransport(
    override var isConnected: Boolean = true,
    var onPacket: (suspend (ByteArray, WriteChannel) -> ByteArray?)? = null
) : Transport {
    private var listener: ((ByteArray) -> Unit)? = null
    val written = mutableListOf<ByteArray>()

    override suspend fun write(data: ByteArray, channel: WriteChannel) {
        written.add(data)
        onPacket?.invoke(data, channel)?.let { listener?.invoke(it) }
    }

    override fun setListener(listener: ((ByteArray) -> Unit)?) {
        this.listener = listener
    }

    override suspend fun close() {
        isConnected = false
    }

    suspend fun pause(ms: Long) = delay(ms)
}
