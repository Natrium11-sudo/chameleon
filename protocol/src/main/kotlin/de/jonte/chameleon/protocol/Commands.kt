package de.jonte.chameleon.protocol

/** Command IDs of the Chameleon Ultra / Lite firmware protocol. */
object Cmd {
    // Basic
    const val GET_APP_VERSION = 1000
    const val CHANGE_DEVICE_MODE = 1001
    const val GET_DEVICE_MODE = 1002
    const val GET_GIT_VERSION = 1017
    const val GET_BATTERY_CHARGE = 1025
    const val GET_BATTERY_CHARGE_EX = 1043

    // Slots
    const val SET_ACTIVE_SLOT = 1003
    const val SET_SLOT_TAG_TYPE = 1004
    const val SET_SLOT_DATA_DEFAULT = 1005
    const val SET_SLOT_ENABLE = 1006
    const val SET_SLOT_TAG_NICK = 1007
    const val GET_SLOT_TAG_NICK = 1008
    const val SAVE_SLOT_NICKS = 1009
    const val GET_ACTIVE_SLOT = 1018
    const val GET_SLOT_INFO = 1019
    const val DELETE_SLOT_INFO = 1024
    const val DELETE_SLOT_TAG_NICK = 1021
    const val GET_ENABLED_SLOTS = 1023
    const val GET_ALL_SLOT_NICKS = 1038

    // Bootloader / device info
    const val ENTER_BOOTLOADER = 1010
    const val GET_DEVICE_CHIP_ID = 1011
    const val GET_DEVICE_BLE_ADDRESS = 1012
    const val GET_DEVICE_TYPE = 1033
    const val GET_DEVICE_CAPABILITIES = 1035

    // Settings
    const val SAVE_SETTINGS = 1013
    const val RESET_SETTINGS = 1014

    // HF reader
    const val HF14A_SCAN = 2000
    const val MF1_IS_SUPPORTED = 2001
    const val MF1_GET_NT_LEVEL = 2002
    const val MF1_CHECK_KEY = 2007
    const val MF1_READ_BLOCK = 2008
    const val MF1_WRITE_BLOCK = 2009
    const val HF14A_RAW = 2010
    const val HF14A_SCAN_KEEP = 2016
    const val HF14A_SNIFF = 2020
    // Round 5: additional commands from official firmware
    const val MF1_STATIC_NESTED_ACQUIRE = 2003
    const val MF1_DARKSIDE_ACQUIRE = 2004
    const val MF1_NESTED_ACQUIRE = 2006
    const val MF1_HARDNESTED_ACQUIRE = 2013
    const val MF1_ENC_NESTED_ACQUIRE = 2014
    const val MF0_ULC_AUTH = 2018
    const val MF0_ULC_READ = 2019
    const val MF0_ULC_WRITE = 2021
    const val MF0_ULC_SET_KEY = 2022
    const val HF14A_GET_CONFIG = 2200
    const val HF14A_SET_CONFIG = 2201
    const val SET_ANIMATION_MODE = 1015
    const val GET_ANIMATION_MODE = 1016
    const val WIPE_FDS = 1020
    const val GET_BUTTON_PRESS_CONFIG = 1026
    const val SET_BUTTON_PRESS_CONFIG = 1027
    const val GET_LONG_BUTTON_PRESS_CONFIG = 1028
    const val SET_LONG_BUTTON_PRESS_CONFIG = 1029
    const val SET_BLE_PAIRING_KEY = 1030
    const val GET_BLE_PAIRING_KEY = 1031
    const val DELETE_ALL_BLE_BONDS = 1032
    const val GET_BLE_PAIRING_ENABLE = 1036
    const val SET_BLE_PAIRING_ENABLE = 1037
    const val MF1_SET_DETECTION_ENABLE = 4004
    const val MF1_GET_DETECTION_COUNT = 4005
    const val MF1_GET_DETECTION_LOG = 4006
    const val MF1_CHECK_KEYS_OF_SECTORS = 2012
    const val MF1_CHECK_KEYS_ON_BLOCK = 2015

    // LF reader
    const val EM410X_SCAN = 3000
    const val LF_T55XX_WRITE = 3016
    const val LF_T55XX_WRITE_FEATURES = 3028
    const val LF_SNIFF = 3031
    const val ADC_GENERIC_READ = 3009
    const val HID_PROX_SCAN = 3002
    const val VIKING_SCAN = 3004
    const val IO_PROX_SCAN = 3010
    const val PAC_SCAN = 3014
    const val JABLOTRON_SCAN = 3019

    // Slot emulator data (HF)
    const val MF1_LOAD_BLOCK_DATA = 4000
    const val MF1_SET_ANTI_COLLISION = 4001
    const val MF1_GET_BLOCK_DATA = 4008
    const val MF1_GET_ANTI_COLL_DATA = 4018

    // Slot emulator data (MF0 / NTAG)
    const val MF0_GET_UID_MAGIC_MODE = 4019
    const val MF0_SET_UID_MAGIC_MODE = 4020
    const val MF0_READ_EMU_PAGES = 4021
    const val MF0_WRITE_EMU_PAGES = 4022
    const val MF0_GET_VERSION_DATA = 4023
    const val MF0_SET_VERSION_DATA = 4024
    const val MF0_GET_SIGNATURE_DATA = 4025
    const val MF0_SET_SIGNATURE_DATA = 4026
    const val MF0_GET_COUNTER_DATA = 4027
    const val MF0_SET_COUNTER_DATA = 4028
    const val MF0_RESET_AUTH_COUNT = 4029
    const val MF0_GET_PAGE_COUNT = 4030

    // LF emulator IDs
    const val SET_EM410X_ID = 5000
    const val GET_EM410X_ID = 5001
    const val SET_HID_PROX_ID = 5002
    const val GET_HID_PROX_ID = 5003
    const val SET_VIKING_ID = 5004
    const val GET_VIKING_ID = 5005
    const val SET_PAC_ID = 5006
    const val GET_PAC_ID = 5007
    const val SET_IO_PROX_ID = 5008
    const val GET_IO_PROX_ID = 5009
    const val SET_JABLOTRON_ID = 5010
    const val GET_JABLOTRON_ID = 5011
    const val SET_IDTECK_ID = 5012
    const val GET_IDTECK_ID = 5013
}

enum class Frequency(val id: Int) {
    UNKNOWN(0), LF(1), HF(2);

    companion object {
        fun fromId(id: Int): Frequency = entries.firstOrNull { it.id == id } ?: UNKNOWN
    }
}

/** Tag types known by the firmware, with their numeric IDs. */
enum class TagType(val id: Int) {
    UNKNOWN(0),
    EM410X(100),
    EM410X_16(101),
    EM410X_32(102),
    EM410X_64(103),
    EM410X_ELECTRA(104),
    PAC(150),
    VIKING(170),
    JABLOTRON(180),
    HID_PROX(200),
    IO_PROX(201),
    IDTECK(310),
    MIFARE_MINI(1000),
    MIFARE_1K(1001),
    MIFARE_2K(1002),
    MIFARE_4K(1003),
    NTAG_210(1107),
    NTAG_212(1108),
    NTAG_213(1100),
    NTAG_215(1101),
    NTAG_216(1102),
    ULTRALIGHT(1103),
    ULTRALIGHT_C(1104),
    ULTRALIGHT_EV1_20(1105),
    ULTRALIGHT_EV1_41(1106),
    HF14A4(3000);

    val isHf: Boolean
        get() = this in HF_TYPES

    val isLf: Boolean
        get() = this in LF_TYPES

    val isMifareClassic: Boolean
        get() = this in CLASSIC_TYPES

    val isUltralight: Boolean
        get() = this in ULTRALIGHT_TYPES

    val isEm410x: Boolean
        get() = this in EM410X_TYPES

    /** Number of blocks for Mifare Classic, number of pages for Ultralight/NTAG. */
    val blockCount: Int
        get() = when (this) {
            MIFARE_MINI -> 20
            MIFARE_1K -> 64
            MIFARE_2K -> 128
            MIFARE_4K -> 256
            ULTRALIGHT, ULTRALIGHT_EV1_20, NTAG_210 -> 16
            ULTRALIGHT_C -> 48
            ULTRALIGHT_EV1_41, NTAG_212 -> 41
            NTAG_213 -> 45
            NTAG_215 -> 135
            NTAG_216 -> 231
            else -> 0
        }

    /** Bytes per block (16 for Classic, 4 for Ultralight/NTAG). */
    val blockSize: Int
        get() = if (isMifareClassic) 16 else 4

    companion object {
        private val HF_TYPES = setOf(
            MIFARE_MINI, MIFARE_1K, MIFARE_2K, MIFARE_4K,
            NTAG_210, NTAG_212, NTAG_213, NTAG_215, NTAG_216,
            ULTRALIGHT, ULTRALIGHT_C, ULTRALIGHT_EV1_20, ULTRALIGHT_EV1_41, HF14A4
        )
        private val LF_TYPES = setOf(
            EM410X, EM410X_16, EM410X_32, EM410X_64, EM410X_ELECTRA,
            PAC, VIKING, JABLOTRON, HID_PROX, IO_PROX, IDTECK
        )
        private val CLASSIC_TYPES = setOf(MIFARE_MINI, MIFARE_1K, MIFARE_2K, MIFARE_4K)
        private val ULTRALIGHT_TYPES = setOf(
            NTAG_210, NTAG_212, NTAG_213, NTAG_215, NTAG_216,
            ULTRALIGHT, ULTRALIGHT_C, ULTRALIGHT_EV1_20, ULTRALIGHT_EV1_41
        )
        private val EM410X_TYPES = setOf(EM410X, EM410X_16, EM410X_32, EM410X_64, EM410X_ELECTRA)

        fun fromId(id: Int): TagType = entries.firstOrNull { it.id == id } ?: UNKNOWN

        /** Parses a tag type from its enum name (case-insensitive). */
        fun fromName(name: String): TagType? =
            entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

        /** Accepts a numeric id, a numeric string or an enum name. Returns UNKNOWN on failure. */
        fun fromAny(value: Any?): TagType {
            return when (value) {
                null -> UNKNOWN
                is TagType -> value
                is Int -> fromId(value)
                is Number -> fromId(value.toInt())
                is String -> {
                    val t = value.trim()
                    if (t.isEmpty()) UNKNOWN
                    else t.toIntOrNull()?.let { fromId(it) }
                        ?: fromName(t)
                        ?: UNKNOWN
                }
                else -> UNKNOWN
            }
        }
    }
}

object MifareUtil {
    const val KEY_A = 0x60
    const val KEY_B = 0x61

    fun sectorCount(type: TagType, isEv1: Boolean = false): Int = when (type) {
        TagType.MIFARE_MINI -> 5
        TagType.MIFARE_1K -> if (isEv1) 18 else 16
        TagType.MIFARE_2K -> 32
        TagType.MIFARE_4K -> 40
        else -> 0
    }

    fun blockCount(type: TagType, isEv1: Boolean = false): Int = when (type) {
        TagType.MIFARE_MINI -> 20
        TagType.MIFARE_1K -> if (isEv1) 72 else 64
        TagType.MIFARE_2K -> 128
        TagType.MIFARE_4K -> 256
        else -> 0
    }

    fun blockCountOfSector(sector: Int): Int = if (sector < 32) 4 else 16

    fun firstBlockOfSector(sector: Int): Int =
        if (sector < 32) sector * 4 else 128 + (sector - 32) * 16

    fun sectorOfBlock(block: Int): Int =
        if (block < 128) block / 4 else 32 + (block - 128) / 16

    fun trailerBlockOfSector(sector: Int): Int =
        if (sector < 32) sector * 4 + 3 else 128 + (sector - 32) * 16 + 15

    fun tagTypeForClassic(type: TagType): TagType = type

    fun bcc(data: ByteArray): Int {
        var b = 0
        for (x in data) b = b xor (x.toInt() and 0xFF)
        return b
    }
}
