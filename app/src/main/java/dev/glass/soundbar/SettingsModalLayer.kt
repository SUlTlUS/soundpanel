package dev.glass.soundbar

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.zeaze.tianyinwallpaper.backdrop.Backdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.LayerBackdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.rememberCanvasBackdrop
import dev.liquidglass.GlassBackdropProvider
import dev.liquidglass.GlassModal
import dev.liquidglass.GlassModalSurface
import dev.liquidglass.GlassModalTransition

/** The framework owns motion, focus, back handling and material; the app owns geometry and data. */
@Composable
internal fun SettingsModalLayer(
    backdrop: Backdrop?,
    onDismissRequest: () -> Unit,
    panelModifier: Modifier,
    shape: Shape,
    scrimColor: Color,
    dark: Boolean,
    description: String,
    visible: Boolean,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.BottomCenter,
    exportedBackdrop: LayerBackdrop? = null,
    solidColor: Color? = null,
    exportPaintedSurface: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val fallback = rememberCanvasBackdrop { drawRect(solidColor ?: Color.Transparent) }
    GlassBackdropProvider(backdrop ?: fallback) {
        GlassModal(
            visible = visible, dark = dark, title = description,
            onDismissRequest = onDismissRequest,
            modifier = modifier, panelModifier = panelModifier, alignment = alignment,
            scrimColor = scrimColor, transition = GlassModalTransition.BottomSheet,
            surface = {
                GlassModalSurface(shape, dark, Modifier.matchParentSize(), exportedBackdrop,
                    solidColor = solidColor, exportPaintedSurface = exportPaintedSurface)
            },
            content = content,
        )
    }
}
