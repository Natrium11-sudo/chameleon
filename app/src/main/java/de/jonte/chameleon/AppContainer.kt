package de.jonte.chameleon

import android.app.Application
import android.content.Context
import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.data.DictionaryStore
import de.jonte.chameleon.data.IdLogStore
import de.jonte.chameleon.data.KeyBankStore
import de.jonte.chameleon.data.SlotColorStore
import de.jonte.chameleon.device.AndroidDevicePlatform
import de.jonte.chameleon.device.DeviceManager
import de.jonte.chameleon.protocol.DefaultKeys
import de.jonte.chameleon.protocol.KeyDictionary

/** Maps errors to user visible text. The UI implementation uses string resources. */
fun interface ErrorText {
    fun of(error: Throwable): String
}

class AppContainer(val context: Context) {
    val deviceManager = DeviceManager(AndroidDevicePlatform(context))
    val cardStore = CardStore(context)
    val dictionaryStore = DictionaryStore(context)
    val slotColorStore = SlotColorStore(context)
    val idLogStore = IdLogStore(context)
    val keyBankStore = KeyBankStore(context)

    val errors: ErrorText = ErrorText { error -> errorText(context, error) }

    fun dictionaries(): List<KeyDictionary> =
        listOf(DefaultKeys.builtInDictionary) + dictionaryStore.loadUser()

    fun keyBytesFor(dictionaryIds: Set<String>): List<ByteArray> {
        val selected = dictionaries().filter { it.id in dictionaryIds }
        return DefaultKeys.toKeyBytes(selected)
    }
}

class ChameleonApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
