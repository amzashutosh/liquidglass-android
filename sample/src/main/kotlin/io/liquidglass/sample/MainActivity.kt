package io.liquidglass.sample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Sample host. Intent extras:
 * - `screen` = `reference` | `showcase` (default reference)
 * - `replay` = `true` on the Reference screen: loops the scripted reference-video timeline.
 * - `fallback` = `Full` | `BlurOnly` | `Solid`: QA, forces a (lower) rendering tier via
 *   [io.liquidglass.LiquidGlassStyle.forceFallback].
 * - `rtl` = `true`: QA, forces `LayoutDirection.Rtl` for the whole screen (the app also declares
 *   `android:supportsRtl`, so an RTL locale or "Force RTL layout direction" works too).
 *
 * `adb shell am start -n io.liquidglass.sample/.MainActivity --es screen reference --es replay true`
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val startScreen = intent.getStringExtra("screen") ?: "reference"
        val replay = intent.getStringExtra("replay")?.toBooleanStrictOrNull()
            ?: intent.getBooleanExtra("replay", false)
        val forced = intent.getStringExtra("fallback")?.let { f ->
            io.liquidglass.LiquidFallback.entries.firstOrNull { it.name.equals(f, ignoreCase = true) }
        }
        val forceRtl = intent.getStringExtra("rtl")?.toBooleanStrictOrNull()
            ?: intent.getBooleanExtra("rtl", false)
        setContent {
            var screen by rememberSaveable { mutableStateOf(startScreen) }
            val dir = if (forceRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                when (screen) {
                    "showcase" -> ShowcaseScreen(forced = forced, onSwitch = { screen = "reference" })
                    else -> ReferenceScreen(replay = replay, forced = forced, onSwitch = { screen = "showcase" })
                }
            }
        }
    }
}
