package io.liquidglass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One tab of a [LiquidGlassTabBar].
 *
 * @property label visible label (11 sp, SemiBold, 1 line).
 * @property icon icon drawn in a 28 dp box, tinted with the selected / unselected color.
 * @property selectedIcon optional icon used while the tab is selected.
 * @property contentDescription accessibility description; defaults to [label].
 */
@Immutable
data class LiquidTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector? = null,
    val contentDescription: String? = null,
)
