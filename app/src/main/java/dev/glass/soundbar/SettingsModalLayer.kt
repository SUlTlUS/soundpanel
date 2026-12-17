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
import dev.liquidglass.GlassBottomSheet
import dev.liquidglass.GlassSheetSpec
import dev.liquidglass.GlassTheme
import dev.liquidglass.GlassHighlightScope
import dev.liquidglass.currentGlassHighlight
import dev.liquidglass.ios27.LocalIos27PageColors

import dev.liquidglass.GlassModal
import dev.liquidglass.GlassModalSurface
import dev.liquidglass.GlassModalTransition

/** Same provider stack as the framework sample's Ios26ModalScope, used by the synced picker sheet. */
@Composable
internal fun Ios26ModalScope(backdrop: Backdrop?, dark: Boolean, content: @Composable () -> Unit) {
    val colors = LocalIos27PageColors.current
    val fallback = rememberCanvasBackdrop { drawRect(colors.page) }
    GlassTheme(darkTheme = dark, accentColor = colors.accent) {
        GlassBackdropProvider(backdrop ?: fallback) {
            GlassHighlightScope(currentGlassHighlight(), content)
        }
    }
}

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
    /** Non-null: adaptive detent sheet (fits content, float inset collapses near the top detent). */
    sheetSpec: GlassSheetSpec? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val native = LocalSettingsAppearance.current.native
    if (native != null) {
        NativeCouiBottomSheet(
            visible = visible,
            onDismissRequest = onDismissRequest,
            modifier = panelModifier,
            content = content,
        )
        return
    }
    val fallback = rememberCanvasBackdrop { drawRect(solidColor ?: Color.Transparent) }
    GlassBackdropProvider(backdrop ?: fallback) {
        if (sheetSpec != null) {
            GlassBottomSheet(
                visible = visible, onDismissRequest = onDismissRequest,
                modifier = modifier, dark = dark, title = description,
                scrimColor = scrimColor, sheetSpec = sheetSpec,
                exportedBackdrop = exportedBackdrop, solidColor = solidColor,
                exportPaintedSurface = exportPaintedSurface,
                panelModifier = panelModifier, content = content,
            )
            return@GlassBackdropProvider
        }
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
