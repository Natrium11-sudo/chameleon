package de.jonte.chameleon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.jonte.chameleon.data.ThemeStore
import de.jonte.chameleon.data.AppThemeMode
import de.jonte.chameleon.ui.ChameleonRoot
import de.jonte.chameleon.ui.ChameleonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ChameleonApp).container
        setContent {
            var themeMode by remember { mutableStateOf(ThemeStore.load(applicationContext)) }
            ChameleonTheme(themeMode) {
                ChameleonRoot(
                    container = container,
                    themeMode = themeMode,
                    onThemeModeChange = { newMode ->
                        themeMode = newMode
                        ThemeStore.save(applicationContext, newMode)
                    }
                )
            }
        }
    }
}
