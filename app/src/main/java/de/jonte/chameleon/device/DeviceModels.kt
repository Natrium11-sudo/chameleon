package de.jonte.chameleon.device

import de.jonte.chameleon.protocol.BatteryInfo
import de.jonte.chameleon.protocol.DeviceModel
import de.jonte.chameleon.protocol.FirmwareVersion
import de.jonte.chameleon.protocol.TagType

enum class LinkType { USB, BLE }

data class DeviceTarget(
    val id: String,
    val name: String,
    val link: LinkType,
    val model: DeviceModel? = null,
    val dfu: Boolean = false,
    val rssi: Int? = null
)

sealed interface DeviceState {
    data object Disconnected : DeviceState
    data class Connecting(val target: DeviceTarget) : DeviceState
    data class Connected(val target: DeviceTarget, val dfu: Boolean) : DeviceState
    data class Error(val reason: ConnectionError) : DeviceState
}

enum class ConnectionError { USB_PERMISSION_DENIED, USB_OPEN_FAILED, BLE_CONNECT_FAILED, NOT_A_CHAMELEON, DEVICE_LOST, UNKNOWN }

enum class ScanError { BLUETOOTH_OFF, PERMISSION_MISSING, FAILED }

data class DeviceInfo(
    val model: DeviceModel = DeviceModel.ULTRA,
    val firmware: FirmwareVersion = FirmwareVersion(0, 0),
    val battery: BatteryInfo? = null,
    val chipId: String = "",
    val bleAddress: String = "",
    val readerMode: Boolean = true,
    val isBle: Boolean = false,
    val dfu: Boolean = false,
    val targetName: String = ""
)

data class SlotState(
    val index: Int,
    val hfType: TagType = TagType.UNKNOWN,
    val lfType: TagType = TagType.UNKNOWN,
    val hfEnabled: Boolean = false,
    val lfEnabled: Boolean = false,
    val hfName: String = "",
    val lfName: String = "",
    val active: Boolean = false
)
