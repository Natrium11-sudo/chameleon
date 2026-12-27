package de.jonte.chameleon

import android.content.Context
import de.jonte.chameleon.device.ConnectException
import de.jonte.chameleon.device.ConnectionError
import de.jonte.chameleon.protocol.CardReadException
import de.jonte.chameleon.protocol.ChameleonTimeoutException
import de.jonte.chameleon.protocol.CommandFailedException
import de.jonte.chameleon.protocol.DeviceDisconnectedException
import de.jonte.chameleon.protocol.DfuException
import de.jonte.chameleon.protocol.UnsupportedCardException
import de.jonte.chameleon.viewmodel.NoCardException
import de.jonte.chameleon.viewmodel.NoClassicCardException
import de.jonte.chameleon.viewmodel.NoDfuConnectionException

/** Turns exceptions into German user text from string resources. */
fun errorText(context: Context, error: Throwable): String {
    return when (error) {
        is DeviceDisconnectedException -> context.getString(R.string.error_disconnected)
        is ChameleonTimeoutException -> context.getString(R.string.error_timeout)
        is CommandFailedException -> context.getString(R.string.error_command_failed, error.status)
        is UnsupportedCardException -> context.getString(R.string.error_unsupported_card)
        is CardReadException -> context.getString(R.string.error_card_read)
        is NoCardException -> context.getString(R.string.error_no_card)
        is NoClassicCardException -> context.getString(R.string.error_no_classic)
        is NoDfuConnectionException -> context.getString(R.string.error_no_dfu_connection)
        is DfuException -> context.getString(R.string.error_dfu, error.message ?: "")
        is ConnectException -> when (error.reason) {
            ConnectionError.USB_PERMISSION_DENIED -> context.getString(R.string.error_usb_permission)
            ConnectionError.USB_OPEN_FAILED -> context.getString(R.string.error_usb_open)
            ConnectionError.BLE_CONNECT_FAILED -> context.getString(R.string.error_ble_connect)
            ConnectionError.NOT_A_CHAMELEON -> context.getString(R.string.error_not_chameleon)
            ConnectionError.DEVICE_LOST -> context.getString(R.string.error_disconnected)
            else -> context.getString(R.string.error_unknown)
        }
        else -> context.getString(R.string.error_unknown_detail, error.message ?: error.javaClass.simpleName)
    }
}
