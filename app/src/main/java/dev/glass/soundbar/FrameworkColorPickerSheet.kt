package dev.glass.soundbar

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zeaze.tianyinwallpaper.backdrop.Backdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.LayerBackdrop
import dev.liquidglass.GlassBottomSheet
import dev.liquidglass.GlassSheetSpec
import dev.glass.soundbar.SettingsModalLayer as LiquidDialogLayer
import dev.liquidglass.ios27.ios27AndroidPane

/**
 * Shared iOS 27 bottom-sheet shell built on the exact LiquidDialog hierarchy:
 * Root -> Scrim -> Panel glass -> Content.
 *
 * Color Picker, Fullscreen and Inspector all reuse this component directly.
 */
@Composable
internal fun Ios27BottomSheetDialog(
    backdrop: Backdrop?,
    dark: Boolean,
    height: Dp,
    scrimColor: Color,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    exportedBackdrop: LayerBackdrop? = null,
    description: String = "颜色选择器弹窗",
    visible: Boolean = true,
    solidColor: Color? = null,
    exportPaintedSurface: Boolean = false,
    sheetSpec: GlassSheetSpec? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    if (sheetSpec != null) {
        Ios26ModalScope(backdrop, dark) {
            GlassBottomSheet(
                visible = visible,
                onDismissRequest = onDismissRequest,
                modifier = modifier,
                dark = dark,
                title = description,
                scrimColor = scrimColor,
                sheetSpec = sheetSpec,
                exportedBackdrop = exportedBackdrop,
                solidColor = solidColor,
                exportPaintedSurface = exportPaintedSurface,
                panelModifier = Modifier.ios27AndroidPane(description, onDismissRequest),
                content = content,
            )
        }
        return
    }
    val glass = LocalSettingsAppearance.current.liquidGlass
    val bottomCorners = rememberSystemBottomCornerRadii()
    val shape = RoundedCornerShape(
        topStart = 32.dp,
        topEnd = 32.dp,
        bottomStart = bottomCorners.start,
        bottomEnd = bottomCorners.end,
    )
    val surface = solidColor ?: if (dark) Color(0xCC2C2C2E) else Color.White.copy(alpha = 0.70f)

    LiquidDialogLayer(
        visible = visible,
        backdrop = if (glass) backdrop else null,
        onDismissRequest = onDismissRequest,
        panelModifier = Modifier.ios27AndroidPane(description, onDismissRequest)
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
            .fillMaxWidth()
            .height(height),
        alignment = Alignment.BottomCenter,
        shape = shape,
        solidColor = if (glass) solidColor else surface.copy(alpha = 1f),
        scrimColor = scrimColor,
        dark = dark,
        exportedBackdrop = exportedBackdrop,
        exportPaintedSurface = exportPaintedSurface,
        modifier = modifier,
        description = description,
        content = content,
    )
}
