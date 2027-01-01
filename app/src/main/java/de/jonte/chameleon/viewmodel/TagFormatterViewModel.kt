package de.jonte.chameleon.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.jonte.chameleon.ErrorText
import de.jonte.chameleon.R
import de.jonte.chameleon.data.LanguageStore
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.CardReader
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.MifareUtil
import de.jonte.chameleon.protocol.TagType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TagFormatState {
    data object Idle : TagFormatState
    data class Running(val progress: Float) : TagFormatState
    data class Done(val message: String) : TagFormatState
    data class Failed(val message: String) : TagFormatState
    data object Cancelled : TagFormatState
}

class TagFormatterViewModel(
    private val deviceManager: DeviceManager,
    private val errors: ErrorText,
    private val context: Context? = null
) : ViewModel() {
    private fun t(resId: Int, vararg args: Any): String =
        context?.let { LanguageStore.localizedContext(it).getString(resId, *args) } ?: ""
    private val _state = MutableStateFlow<TagFormatState>(TagFormatState.Idle)
    val state: StateFlow<TagFormatState> = _state.asStateFlow()
    private var job: Job? = null

    fun format() {
        if (job?.isActive == true) return
        _state.value = TagFormatState.Running(0f)
        job = viewModelScope.launch {
            try {
                val client = deviceManager.requireClient()
                val reader = CardReader(client)
                val scan = reader.scanHf() ?: throw IllegalStateException("NO_CARD")
                val defaultKey = Hex.decode("FFFFFFFFFFFF")
                if (scan.tagType.isMifareClassic) {
                    val count = MifareUtil.blockCount(scan.tagType, scan.isEv1)
                    // reset trailers + zero blocks
                    for (block in 1 until count) {
                        if (MifareUtil.trailerBlockOfSector(MifareUtil.sectorOfBlock(block)) == block) {
                            // trailer block: keys FFFFFFFFFFFF, access bits default
                            val trailer = defaultKey + byteArrayOf(0xFF.toByte(), 0x07.toByte(), 0x80.toByte(), 0x69.toByte()) + defaultKey
                            safeWrite { client.mf1WriteBlock(block, MifareUtil.KEY_A, defaultKey, trailer) }
                        } else {
                            safeWrite { client.mf1WriteBlock(block, MifareUtil.KEY_A, defaultKey, ByteArray(16)) }
                        }
                        _state.value = TagFormatState.Running((block + 1).toFloat() / count)
                    }
                } else if (scan.tagType.isUltralight) {
                    val pages = scan.tagType.blockCount
                    for (page in 0 until pages) {
                        safeWrite {
                            client.send14ARaw(byteArrayOf(0xA2.toByte(), page.toByte(), 0.toByte(), 0.toByte(), 0.toByte(), 0.toByte()), checkResponseCrc = false)
                        }
                        _state.value = TagFormatState.Running((page + 1).toFloat() / pages)
                    }
                } else {
                    throw IllegalStateException("UNSUPPORTED")
                }
                _state.value = TagFormatState.Done(t(R.string.ui_55aefca0))
            } catch (e: CancellationException) {
                _state.value = TagFormatState.Cancelled
            } catch (e: Exception) {
                deviceManager.handleIfLost(e)
                _state.value = TagFormatState.Failed(errors.of(e))
            }
        }
    }

    private suspend fun safeWrite(block: suspend () -> Unit) {
        try { block() } catch (_: Exception) { }
    }

    fun stop() {
        if (_state.value is TagFormatState.Running) _state.value = TagFormatState.Cancelled
        job?.cancel()
        job = null
    }

    fun reset() {
        if (_state.value !is TagFormatState.Running) _state.value = TagFormatState.Idle
    }
}
