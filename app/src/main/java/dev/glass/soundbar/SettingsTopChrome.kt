package dev.glass.soundbar

import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zeaze.tianyinwallpaper.backdrop.backdrops.rememberCanvasBackdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.rememberLayerBackdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.layerBackdrop
import com.zeaze.tianyinwallpaper.backdrop.Backdrop
import com.zeaze.tianyinwallpaper.backdrop.drawPlainBackdrop
import com.zeaze.tianyinwallpaper.backdrop.effects.blur
import com.zeaze.tianyinwallpaper.backdrop.effects.runtimeShaderEffect
import com.zeaze.tianyinwallpaper.ui.commom.ProgressiveBlurContent
import dev.liquidglass.ios27.Ios27Tokens
import dev.liquidglass.ios27.Ios27AndroidDesignBehavior
import dev.liquidglass.ios27.LocalIos27PageColors

/**
 * Theme-style page chrome: the large title scrolls with content below a 54dp gap.
 * The progressive top blur follows the current page's scroll position.
 * Recorder and chrome remain independent sibling layers.
 */
@Composable
internal fun SettingsPageScaffold(
    scrollState: ScrollState,
    dark: Boolean,
    onRestart: () -> Unit,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modalContent: @Composable (Backdrop) -> Unit,
    content: @Composable BoxScope.(topPadding: Dp) -> Unit,
) {
    val colors = LocalIos27PageColors.current
    val native = LocalSettingsAppearance.current.native != null
    val backdrop: Backdrop
    val source: Modifier
    if (native) {
        backdrop = rememberCanvasBackdrop { drawRect(colors.page) }
        source = Modifier
    } else {
        val layerBackdrop = rememberLayerBackdrop { drawRect(colors.page); drawContent() }
        backdrop = layerBackdrop
        source = Modifier.layerBackdrop(layerBackdrop)
    }
    val systemDensity = LocalDensity.current
    val topInset = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    Box(
        Modifier.fillMaxSize().background(colors.page)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
    ) {
        Ios27AndroidDesignBehavior(systemDensity) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(colors.page).then(source)) {
                    content(topInset + Ios27Tokens.CompactHeaderHeight.dp)
                }
                // Sibling overlays stay outside the recorder to avoid sampling themselves.
                SettingsTopProgressiveBlur(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    backdrop = if (native) null else backdrop,
                    scrollState = scrollState,
                    isLightTheme = !dark,
                    surfaceColor = colors.page,
                    // The title scrolls with content; only the safe inset is fixed.
                    appBarHeight = topInset,
                )
                SettingsTabBar(
                    selectedTabIndex = selectedTabIndex,
                    onTabSelected = onTabSelected,
                    onRestart = onRestart,
                    backdrop = backdrop,
                    isLightTheme = !dark,
                    // COUI's 88dp host already centers the 56dp bar with 16dp below it.
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (native) 0.dp else 12.dp),
                )
                modalContent(backdrop)
            }
        }
    }
}

private const val SoftwareProgressiveBlurMaskShader = """
uniform shader content;
uniform float2 size;
uniform float solidEnd;

half4 main(float2 coord) {
    float edge = clamp(coord.y / max(size.y, 1.0), 0.0, 1.0);
    float alpha = 1.0 - smoothstep(solidEnd, 1.0, edge);
    return content.eval(coord) * alpha;
}
"""

@Composable
internal fun SettingsTopProgressiveBlur(
    backdrop: Backdrop?,
    scrollState: ScrollState,
    isLightTheme: Boolean,
    surfaceColor: Color,
    appBarHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val fadeDistancePx = with(LocalDensity.current) { 30.dp.toPx() }
    if (LocalSettingsAppearance.current.native != null) {
        val visibility by remember(scrollState, fadeDistancePx) {
            derivedStateOf { (scrollState.value / fadeDistancePx).coerceIn(0f, 1f) }
        }
        ProgressiveBlurContent(
            modifier = modifier,
            backdrop = backdrop,
            isLightTheme = isLightTheme,
            strength = 1f,
            visibility = visibility,
            surfaceColor = surfaceColor,
            appBarHeight = appBarHeight + 16.dp,
            scrollDriven = true,
        )
        return
    }
    if (backdrop == null) return
    val totalHeight = appBarHeight + 64.dp
    val solidFraction = (appBarHeight / totalHeight).coerceIn(0.25f, 0.55f) * 0.8f
    val topScrim = if (isLightTheme) 0.55f else 0.45f
    val midScrim = if (isLightTheme) 0.22f else 0.16f
    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = (scrollState.value / fadeDistancePx).coerceIn(0f, 1f)
            }
            .drawPlainBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    blur(20.dp.toPx())
                    runtimeShaderEffect(
                        key = "AlphaMask",
                        shaderString = SoftwareProgressiveBlurMaskShader,
                        uniformShaderName = "content",
                    ) {
                        setFloatUniform("size", size.width, size.height)
                        setFloatUniform("solidEnd", solidFraction)
                    }
                },
            )
            .background(
                Brush.verticalGradient(
                    0.0f to surfaceColor.copy(alpha = topScrim),
                    0.55f to surfaceColor.copy(alpha = midScrim),
                    1.0f to Color.Transparent,
                ),
            )
            .height(totalHeight)
            .fillMaxWidth(),
    )
}
