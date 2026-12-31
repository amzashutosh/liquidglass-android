package io.liquidglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.liquidglass.LiquidFallback
import io.liquidglass.LiquidGlassDefaults
import io.liquidglass.LiquidGlassTabBar
import io.liquidglass.LiquidGlassTokens
import io.liquidglass.LiquidTabBarState
import io.liquidglass.rememberLiquidTabBarState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Reproduces the reference video layout: #F2F2F2 background, 300 dp bar centered, 4 tabs. */
@Composable
fun ReferenceScreen(replay: Boolean, forced: LiquidFallback? = null, onSwitch: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val state = rememberLiquidTabBarState()
    Box(
        Modifier
            .fillMaxSize()
            .background(LiquidGlassTokens.Background),
    ) {
        LiquidGlassTabBar(
            items = ReferenceTabs,
            selectedIndex = selected,
            onSelect = { selected = it },
            modifier = Modifier
                .align(Alignment.Center)
                .width(LiquidGlassTokens.BarWidthReference),
            style = LiquidGlassDefaults.barStyle().copy(forceFallback = forced),
            lensStyle = LiquidGlassDefaults.lensReleasedStyle().copy(forceFallback = forced),
            lensPressedStyle = LiquidGlassDefaults.lensPressedStyle().copy(forceFallback = forced),
            state = state,
        )
        Text(
            text = (if (replay) "Reference replay  ·  " else "") + (forced?.let { "$it  ·  " } ?: "") + "Showcase →",
            color = Color(0xFF8E8E93),
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp)
                .clickable(onClick = onSwitch)
                .padding(8.dp),
        )
    }
    if (replay) {
        LaunchedEffect(state) { runReferenceReplay(state) }
    }
}

/**
 * Scripted reference timeline (spec §1), looped every 3.5 s. Uses the bar's scripted-input hooks,
 * which run the same gesture state machine as real touches. Bar = 300 dp, centers 46.5 / 115.5 /
 * 184.5 / 253.5 dp.
 */
private suspend fun runReferenceReplay(state: LiquidTabBarState) {
    val home = 46.5f
    val library = 253.5f
    delay(600) // let the bar lay out
    while (kotlin.coroutines.coroutineContext.isActive) {
        val t0 = System.nanoTime()
        suspend fun at(t: Float) {
            val wait = (t0 + (t * 1e9).toLong() - System.nanoTime()) / 1_000_000
            if (wait > 0) delay(wait)
        }
        suspend fun pull(from: Float, to: Float, start: Float, dur: Float = 0.10f) {
            val steps = 7
            for (i in 1..steps) {
                at(start + dur * i / steps)
                state.scriptMove(from + (to - from) * i / steps)
            }
        }
        fun tap(x: Float) { state.scriptDown(x); state.scriptUp() }

        // 0.00–0.45 pressed on Home, pulled left (overdrag ~75 dp -> ~21 dp stretch), held
        at(0f); state.scriptDown(home)
        pull(home, home - 75f, 0f)
        // ~0.48 lift; select Library -> released travel (lift time fitted to the spec §1 timeline)
        at(0.48f); state.scriptUp(); tap(library)
        // 1.05–1.95 pressed on Library, pulled right, held
        at(1.05f); state.scriptDown(library)
        pull(library, library + 75f, 1.05f)
        // 2.00 lift; select Home -> travel back
        at(2.00f); state.scriptUp(); tap(home)
        // 2.55 pressed again, overdrag left, held to 3.45
        at(2.55f); state.scriptDown(home)
        pull(home, home - 75f, 2.55f, dur = 0.15f)
        at(3.45f); state.scriptUp()
        at(3.5f)
    }
}
