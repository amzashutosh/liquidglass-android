package io.liquidglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.liquidglass.LiquidFallback
import io.liquidglass.LiquidGlassButton
import io.liquidglass.LiquidGlassDefaults
import io.liquidglass.LiquidGlassSurface
import io.liquidglass.LiquidGlassTabBar
import io.liquidglass.LiquidGlassToggle
import io.liquidglass.liquidBackdrop
import io.liquidglass.rememberLiquidBackdrop

private val palettes = listOf(
    listOf(Color(0xFFFF5F6D), Color(0xFFFFC371)),
    listOf(Color(0xFF2193B0), Color(0xFF6DD5ED)),
    listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0)),
    listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
    listOf(Color(0xFFFC466B), Color(0xFF3F5EFB)),
    listOf(Color(0xFFF7971E), Color(0xFFFFD200)),
)

/** Colorful scrolling content under a backdrop; tab bar, surface card, button and toggle on top. */
@Composable
fun ShowcaseScreen(forced: LiquidFallback? = null, onSwitch: () -> Unit) {
    val backdrop = rememberLiquidBackdrop()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var toggled by rememberSaveable { mutableStateOf(true) }
    var clicks by remember { mutableIntStateOf(0) }
    val scroll = rememberScrollState()

    Box(Modifier.fillMaxSize().background(Color.White)) {
        // ---- Recorded content ----
        Column(
            Modifier
                .fillMaxSize()
                .liquidBackdrop(backdrop)
                .background(Color(0xFFF7F7F7))
                .verticalScroll(scroll)
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                "${ReferenceTabs[selected].label}",
                fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111),
            )
            repeat(14) { i ->
                val pal = palettes[(i + selected) % palettes.size]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(if (i % 3 == 0) 180.dp else 110.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(pal)),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        "Card ${i + 1}  ·  Liquid glass over arbitrary content",
                        color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                Text(
                    "The quick brown fox jumps over the lazy dog. Refraction bends these lines near the glass rim.",
                    color = Color(0xFF333333), fontSize = 15.sp,
                )
            }
            Spacer(Modifier.height(160.dp))
        }

        // ---- Glass on top (outside the recorded subtree) ----
        LiquidGlassSurface(
            backdrop = backdrop,
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                .fillMaxWidth()
                .height(110.dp),
            shape = RoundedCornerShape(28.dp),
            style = LiquidGlassDefaults.surfaceStyle().copy(tintAlpha = 0.35f, forceFallback = forced),
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("LiquidGlassSurface", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = Color(0xFF111111))
                    Text("Blur 12 dp + edge refraction", fontSize = 13.sp, color = Color(0xFF555555))
                }
                LiquidGlassToggle(checked = toggled, onCheckedChange = { toggled = it }, backdrop = backdrop)
            }
        }

        LiquidGlassButton(
            onClick = onSwitch,
            backdrop = backdrop,
            style = LiquidGlassDefaults.buttonStyle().copy(forceFallback = forced),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 24.dp, bottom = 114.dp),
        ) {
            Icon(Icons.Rounded.ArrowBack, contentDescription = null, tint = Color(0xFF111111), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reference", color = Color(0xFF111111), fontWeight = FontWeight.Medium)
        }

        LiquidGlassButton(
            onClick = { clicks++ },
            backdrop = backdrop,
            shape = CircleShape,
            style = LiquidGlassDefaults.buttonStyle().copy(forceFallback = forced),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 24.dp, bottom = 110.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add ($clicks)", tint = Color(0xFF111111), modifier = Modifier.size(26.dp))
        }

        LiquidGlassTabBar(
            items = ReferenceTabs,
            selectedIndex = selected,
            onSelect = { selected = it },
            backdrop = backdrop,
            style = LiquidGlassDefaults.barStyle().copy(tintAlpha = 0.55f, forceFallback = forced),
            lensStyle = LiquidGlassDefaults.lensReleasedStyle().copy(forceFallback = forced),
            lensPressedStyle = LiquidGlassDefaults.lensPressedStyle().copy(forceFallback = forced),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .width(320.dp),
        )
    }
}
