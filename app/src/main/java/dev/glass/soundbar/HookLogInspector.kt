package dev.glass.soundbar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zeaze.tianyinwallpaper.backdrop.Backdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.rememberLayerBackdrop
import dev.liquidglass.GlassBackdropProvider
import dev.liquidglass.GlassButton
import com.zeaze.tianyinwallpaper.catalog.components.LiquidButtonStyle
import dev.liquidglass.ios27.Ios27ListRow
import dev.liquidglass.ios27.Ios27ListSection
import dev.liquidglass.ios27.Ios27PageContent
import dev.liquidglass.ios27.Ios27Tokens
import dev.glass.soundbar.SettingsModalLayer as LiquidDialogLayer
import dev.liquidglass.GlassSheetSpec
import dev.liquidglass.ios27.LocalIos27PageColors
import dev.liquidglass.ios27.ios27AndroidPane

private val InspectorToolbarStyle = LiquidButtonStyle(
    height = 44.dp, horizontalPadding = 0.dp, contentSpacing = 0.dp,
    blurRadius = 6.dp, lensRadiusX = 30.dp, lensRadiusY = 21.dp,
)

private const val InspectorGroupAlpha = 0.56f

/** Business content for the framework's Type=Inspector (12740-24122). */
@Composable
internal fun HookLogInspector(
    visible: Boolean,
    priority: Int,
    dark: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onLevelSelected: (Int) -> Unit,
) {
    val colors = LocalIos27PageColors.current
    SettingsInspector("Hook 日志级别", visible, dark, backdrop, onDismiss) {
        Ios27ListSection {
            SettingsListRows(HookLogLevel.entries) { level ->
                val checked = HookLogLevel.fromPriority(priority) == level
                Ios27ListRow(
                    title = level.title,
                    modifier = Modifier.semantics { selected = checked },
                    disclosure = false,
                    onClick = { onLevelSelected(level.priority) },
                    trailing = {
                        if (checked) Icon(Icons.Rounded.Check, "已选择", tint = colors.accent, modifier = Modifier.size(22.dp))
                    },
                )
            }
        }
    }
}

@Composable
internal fun SettingsInspector(
    title: String,
    visible: Boolean,
    dark: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalIos27PageColors.current
    val glass = LocalSettingsAppearance.current.liquidGlass
    val native = LocalSettingsAppearance.current.native != null
    val sheetBackdrop = rememberLayerBackdrop()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        LiquidDialogLayer(
            visible = visible,
            backdrop = if (glass) backdrop else null,
            onDismissRequest = onDismiss,
            // Liquid Glass: GlassBottomSheet owns detents, height and the 8dp float inset.
            panelModifier = Modifier.ios27AndroidPane(title, onDismiss)
                .widthIn(max = Ios27Tokens.ReadableWidth.dp).fillMaxWidth()
                .then(if (native) Modifier.heightIn(max = (maxHeight - 16.dp).coerceAtLeast(1.dp)) else Modifier),
            sheetSpec = if (native) null else GlassSheetSpec(),
            alignment = Alignment.BottomCenter,
            shape = RectangleShape,
            scrimColor = Color.Transparent,
            dark = dark,
            exportedBackdrop = sheetBackdrop,
            solidColor = if (glass) null else colors.page,
            description = title,
        ) {
            val inspectorColors = colors.copy(group = colors.group.copy(alpha = InspectorGroupAlpha))
            CompositionLocalProvider(LocalIos27PageColors provides inspectorColors) {
                val pageContent: @Composable () -> Unit = {
                    Ios27PageContent(
                        Modifier.fillMaxWidth().padding(top = 76.dp, bottom = 16.dp)
                            .verticalScroll(rememberScrollState()),
                        content = content,
                    )
                }
                if (native) {
                    pageContent()
                } else {
                    GlassBackdropProvider(sheetBackdrop) { pageContent() }
                }
            }
            if (!native) {
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 5.dp).size(58.dp, 4.dp)
                        .clip(RoundedCornerShape(100.dp)).background(Color(0xFFCCCCCC)),
                )
            }
            Text(
                title, color = colors.label, style = Ios27Tokens.Type.Headline,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 29.dp),
            )
            if (native) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = (-16).dp, y = 16.dp).size(44.dp)
                        .clip(CircleShape).background(colors.accent).clickable(onClick = onDismiss)
                        .semantics { contentDescription = "完成" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            } else {
                GlassButton(
                    onClick = onDismiss,
                    backdrop = sheetBackdrop,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = (-16).dp, y = 16.dp).size(44.dp)
                        .semantics { contentDescription = "完成" },
                    tint = colors.accent,
                    style = InspectorToolbarStyle,
                    height = 44.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}
