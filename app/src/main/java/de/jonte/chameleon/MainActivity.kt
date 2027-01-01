package de.jonte.chameleon

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import de.jonte.chameleon.data.AppThemeMode
import de.jonte.chameleon.data.LanguageStore
import de.jonte.chameleon.data.AppLanguage
import de.jonte.chameleon.data.ThemeStore
import de.jonte.chameleon.ui.ChameleonRoot
import de.jonte.chameleon.ui.ChameleonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ChameleonApp).container
        setContent {
            var themeMode by remember { mutableStateOf(ThemeStore.load(applicationContext)) }
            var language by remember { mutableStateOf(LanguageStore.load(applicationContext)) }
            val localizedContext = remember(language) { applicationContext.withLocale(language) }
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalActivityResultRegistryOwner provides this@MainActivity
            ) {
                ChameleonTheme(themeMode) {
                    ChameleonRoot(
                        container = container,
                        themeMode = themeMode,
                        languageMode = language,
                        onThemeModeChange = { newMode ->
                            themeMode = newMode
                            ThemeStore.save(applicationContext, newMode)
                        },
                        onLanguageModeChange = { newLanguage ->
                            language = newLanguage
                            LanguageStore.save(applicationContext, newLanguage)
                        }
                    )
                }
            }
        }
    }
}

fun Context.withLocale(language: AppLanguage): Context {
    val locale = when (language) {
        AppLanguage.DE -> java.util.Locale("de")
        AppLanguage.EN -> java.util.Locale("en")
    }
    java.util.Locale.setDefault(locale)
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}