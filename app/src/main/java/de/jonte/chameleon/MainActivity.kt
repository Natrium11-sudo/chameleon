package de.jonte.chameleon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import de.jonte.chameleon.ui.ChameleonRoot
import de.jonte.chameleon.ui.ChameleonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ChameleonApp).container
        setContent {
            ChameleonTheme {
                ChameleonRoot(container)
            }
        }
    }
}
