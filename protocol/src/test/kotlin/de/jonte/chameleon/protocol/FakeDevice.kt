package de.jonte.chameleon.protocol

/** Emulates the device side of the protocol on top of a FakeTransport. */
class FakeDevice(
    val handler: suspend (command: Int, data: ByteArray) -> Response
) {
    val calls = mutableListOf<Pair<Int, ByteArray>>()
    private val parser = FrameParser()
    val transport = FakeTransport(handler = { bytes ->
        val frames = parser.feed(bytes)
        val frame = frames.firstOrNull() ?: return@FakeTransport null
        calls.add(frame.command to frame.data)
        val resp = handler(frame.command, frame.data)
        FrameCodec.encode(resp.command, resp.status, resp.data)
    })

    fun client() = ChameleonClient(transport)
}

fun ok(command: Int, data: ByteArray = ByteArray(0)) = Response(command, 0, data)
