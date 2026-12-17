package dev.glass.soundbar

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Build
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.liquidglass.GlassBackdropProvider
import dev.liquidglass.GlassMenuAction
import dev.liquidglass.GlassMenuMaterialScope
import dev.liquidglass.GlassMorphMenu
import dev.liquidglass.currentGlassHighlight
import dev.liquidglass.ios27.Ios27IndicatorGlyph
import dev.liquidglass.ios27.Ios27IndicatorVariant
import dev.liquidglass.ios27.Ios27ListRow
import dev.liquidglass.ios27.Ios27ListTypography
import dev.liquidglass.ios27.LocalIos27ListTypography
import dev.liquidglass.ios27.Ios27ListSection
import dev.liquidglass.ios27.Ios27ListRows
import dev.liquidglass.ios27.Ios27Tokens
import dev.liquidglass.ios27.Ios27PageContent
import dev.liquidglass.ios27.Ios27PageHeader
import dev.liquidglass.ios27.Ios27PageSurface
import dev.liquidglass.ios27.Ios27PageTheme
import dev.liquidglass.ios27.LocalIos27PageColors
import dev.liquidglass.GlassSlider
import dev.liquidglass.GlassSwitch
import dev.liquidglass.GlassTheme
import dev.liquidglass.ios27.ios27PressedClickable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import com.zeaze.tianyinwallpaper.backdrop.backdrops.rememberCanvasBackdrop
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.isForceDarkAllowed = false
        setContent {
            SettingsAppearanceHost(this) {
                CompositionLocalProvider(LocalIos27ListTypography provides SettingsListTypography) {
                    ActivationPage(this)
                }
            }
        }
    }
}

// ColorOS Settings: COUI preference titles/categories use sans-serif-medium.
internal val SettingsListTypography = Ios27ListTypography(
    title = Ios27Tokens.Type.Body.copy(fontWeight = FontWeight.Medium),
    sectionWeight = FontWeight.Medium,
)

@Composable
private fun ActivationPage(activity: MainActivity) {
    val context: Context = activity
    val dark = isSystemInDarkTheme()
    var active by remember { mutableStateOf(ActivationStatus.isReady()) }
    var settings by remember { mutableStateOf(PanelSettings.local(context)) }
    var launcherVisible by remember { mutableStateOf(LauncherIcon.isVisible(context)) }
    var panelAdjustment by rememberSaveable { mutableStateOf(PanelAdjustment.TONE) }
    var panelInspectorVisible by rememberSaveable { mutableStateOf(false) }
    var logInspectorVisible by rememberSaveable { mutableStateOf(false) }
    var popupTarget by remember { mutableStateOf<MaterialPopupTarget?>(null) }
    var popupMounted by remember { mutableStateOf(false) }
    var lastPopupTarget by remember { mutableStateOf(MaterialPopupTarget.PANEL) }
    if (popupTarget != null) lastPopupTarget = popupTarget!!
    var panelAnchorRect by remember { mutableStateOf(Rect.Zero) }
    var settingsAnchorRect by remember { mutableStateOf(Rect.Zero) }
    var panelAnchorView by remember { mutableStateOf<View?>(null) }
    var settingsAnchorView by remember { mutableStateOf<View?>(null) }
    var modalOrigin by remember { mutableStateOf(Offset.Zero) }
    var iconColorStream by rememberSaveable { mutableIntStateOf(0) }
    var iconColorVisible by rememberSaveable { mutableStateOf(false) }
    var iconColorRequest by rememberSaveable { mutableIntStateOf(0) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val panelScroll = rememberScrollState()
    val shortcutsScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val selectTab = rememberUpdatedState<(Int) -> Unit> { index ->
        popupTarget = null
        popupMounted = false
        if (index != tab) {
            tab = index
            activity.window.decorView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    val onTabSelected = remember { { index: Int -> selectTab.value(index) } }
    val appearance = LocalSettingsAppearance.current
    LaunchedEffect(appearance.native) {
        if (appearance.native != null) popupMounted = false
    }
    fun saveSettings(value: PanelSettings) {
        settings = value
        PanelSettings.save(context, value)
    }
    val saveLogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { destination ->
        if (destination == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val source = PanelSettings.uri.buildUpon().path("debug-log").build()
                    val input = context.contentResolver.openInputStream(source)
                        ?: error("Unable to open diagnostic snapshot")
                    input.use { stream ->
                        val output = context.contentResolver.openOutputStream(destination, "w")
                            ?: error("Unable to open destination")
                        output.use { stream.copyTo(it) }
                    }
                }
            }
            Toast.makeText(
                context,
                if (result.isSuccess) "日志已保存" else "日志保存失败",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        activity.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                active = ActivationStatus.isReady()
                delay(2_000L)
            }
        }
    }

    SettingsPageTheme(dark) {
        ConfigureSoundbarSystemBars(activity, dark)
        SettingsPageScaffold(
            scrollState = when (tab) {
                0 -> panelScroll
                1 -> shortcutsScroll
                else -> settingsScroll
            },
            dark = dark,
            onRestart = { ActivationStatus.requestScopeRestart() },
            selectedTabIndex = tab,
            onTabSelected = onTabSelected,
            modalContent = { backdrop ->
                SettingsInspector(
                    title = panelAdjustment.title,
                    visible = panelInspectorVisible,
                    dark = dark,
                    backdrop = backdrop,
                    onDismiss = { panelInspectorVisible = false },
                ) {
                    androidx.compose.runtime.key(panelAdjustment) {
                        PanelAdjustmentControls(panelAdjustment, settings, ::saveSettings)
                    }
                }
                androidx.compose.runtime.key(iconColorRequest) {
                    val stream = VolumeIconStream.entries[iconColorStream]
                    VolumeIconColorPicker(
                        visible = iconColorVisible, stream = stream, initialColor = stream.color(settings),
                        dark = dark, backdrop = backdrop,
                        onSave = { saveSettings(stream.withColor(settings, it)) },
                        onDismiss = { iconColorVisible = false },
                    )
                }
                HookLogInspector(
                    visible = logInspectorVisible,
                    priority = settings.hookLogLevel,
                    dark = dark,
                    backdrop = backdrop,
                    onDismiss = { logInspectorVisible = false },
                    onLevelSelected = { saveSettings(settings.copy(hookLogLevel = it)) },
                )
                Box(Modifier.fillMaxSize().onGloballyPositioned { modalOrigin = it.positionInWindow() }) {
                    val target = lastPopupTarget
                    val targetMaterial = when (target) {
                        MaterialPopupTarget.PANEL -> settings.materialStyle()
                        MaterialPopupTarget.SETTINGS -> appearance.material
                    }
                    val onSelectMaterial: (MaterialStyle) -> Unit = { style ->
                        when (target) {
                            MaterialPopupTarget.PANEL -> saveSettings(settings.withMaterialStyle(style))
                            MaterialPopupTarget.SETTINGS -> appearance.onMaterialChange(style)
                        }
                    }
                    if (appearance.native != null) {
                        NativeMaterialPopupMenu(
                            expanded = popupTarget != null,
                            anchorView = when (target) {
                                MaterialPopupTarget.PANEL -> panelAnchorView
                                MaterialPopupTarget.SETTINGS -> settingsAnchorView
                            },
                            selected = targetMaterial,
                            onSelect = onSelectMaterial,
                            onDismissRequest = { popupTarget = null },
                        )
                    } else {
                        val anchorWindow = when (target) {
                            MaterialPopupTarget.PANEL -> panelAnchorRect
                            MaterialPopupTarget.SETTINGS -> settingsAnchorRect
                        }
                        val actions = MaterialStyle.entries.map { candidate ->
                            GlassMenuAction(
                                text = candidate.title,
                                selected = candidate == targetMaterial,
                                onClick = {
                                    onSelectMaterial(candidate)
                                    popupTarget = null
                                },
                            )
                        }
                        val colors = LocalIos27PageColors.current
                        GlassBackdropProvider(backdrop) {
                            GlassMenuMaterialScope {
                                GlassMorphMenu(
                                    expanded = popupTarget != null && anchorWindow != Rect.Zero,
                                    anchor = anchorWindow.translate(-modalOrigin),
                                    actions = actions,
                                    dark = dark,
                                    onDismiss = { popupTarget = null },
                                    onReturnComplete = { if (popupTarget == null) popupMounted = false },
                                    highlightStyle = currentGlassHighlight(),
                                    sourceSurface = { MaterialPopupValue(targetMaterial, colors.secondaryLabel) },
                                    sourceContent = { MaterialPopupValue(targetMaterial, colors.secondaryLabel) },
                                )
                            }
                        }
                    }
                }
            },
        ) { topPadding ->
            SettingsTabPageTransition(tab, Modifier.fillMaxSize()) { page ->
                Ios27PageContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(when (page) {
                            0 -> panelScroll
                            1 -> shortcutsScroll
                            else -> settingsScroll
                        })
                        .padding(top = topPadding, bottom = 108.dp),
                ) {
                    Ios27PageHeader(SettingsTab.entries[page].title, compact = false)
                    if (page == 0) {
                        MaterialSection(
                            settings = settings,
                            hideMaterialValue = appearance.native == null && popupMounted && lastPopupTarget == MaterialPopupTarget.PANEL,
                            onChange = ::saveSettings,
                            onMaterialAnchorRect = { panelAnchorRect = it },
                            onMaterialAnchorView = { panelAnchorView = it },
                            onMaterialAnchorViewRelease = { if (panelAnchorView === it) panelAnchorView = null },
                            onOpenMaterialMenu = {
                                if (appearance.native == null && panelAnchorRect != Rect.Zero) popupMounted = true
                                popupTarget = MaterialPopupTarget.PANEL
                            },
                            onOpenTone = {
                                panelAdjustment = PanelAdjustment.TONE
                                panelInspectorVisible = true
                            },
                        )
                        Ios27ListSection(title = "调节参数") {
                            val adjustments = listOf(PanelAdjustment.RADIUS, PanelAdjustment.LENGTH, PanelAdjustment.POSITION)
                            SettingsListRows(adjustments) { adjustment ->
                                Ios27ListRow(
                                    title = adjustment.title,
                                    onClick = {
                                        panelAdjustment = adjustment
                                        panelInspectorVisible = true
                                    },
                                )
                            }
                        }
                        AppearanceSection(
                            settings = settings,
                            lifecycle = activity.lifecycle,
                            onChange = ::saveSettings,
                        )
                        VolumeIconColorSection(settings, onReset = {
                            saveSettings(settings.copy(mediaIconColor = null, ringerIconColor = null,
                                notificationIconColor = null, alarmIconColor = null, callIconColor = null))
                        }) { stream ->
                            iconColorStream = stream.ordinal
                            iconColorRequest++
                            iconColorVisible = true
                        }
                    } else if (page == 1) {
                        Ios27ListSection(title = "快捷按钮") {
                            val switches = listOf(
                                SwitchSetting("响铃模式", settings.ringerButton) { saveSettings(settings.copy(ringerButton = it)) },
                                SwitchSetting("勿扰", settings.dndButton) { saveSettings(settings.copy(dndButton = it)) },
                                SwitchSetting("耳机模式", settings.headsetButton) { saveSettings(settings.copy(headsetButton = it)) },
                            )
                            SettingsListRows(switches) { row ->
                                SettingSwitchRow(row.title, row.checked, row.onCheckedChange)
                            }
                        }
                        Ios27ListSection(title = "耳机模式切换") {
                            val colors = LocalIos27PageColors.current
                            SettingsListRows(EarphoneMode.entries) { mode ->
                                val checked = settings.headsetModes and mode.bit != 0
                                Ios27ListRow(
                                    title = mode.title,
                                    modifier = Modifier.semantics { selected = checked },
                                    disclosure = false,
                                    onClick = { saveSettings(settings.copy(headsetModes = settings.headsetModes xor mode.bit)) },
                                    trailing = {
                                        if (checked) Icon(Icons.Rounded.Check, "已选择", tint = colors.accent, modifier = Modifier.size(22.dp))
                                    },
                                )
                            }
                        }
                    } else {
                        Ios27ListSection(title = "模块") {
                            SettingsListRows(MaintenanceRow.entries) { row ->
                                when (row) {
                                    MaintenanceRow.ENABLED -> SettingSwitchRow("启用模块", settings.enabled) {
                                        saveSettings(settings.copy(enabled = it))
                                    }
                                    MaintenanceRow.STATUS -> Ios27ListRow(
                                        title = "LSPosed",
                                        detail = if (active) "已就绪" else "未激活",
                                        onClick = if (active) null else ({
                                            ActivationStatus.requestScope(context) { error ->
                                                activity.runOnUiThread {
                                                    active = ActivationStatus.isReady()
                                                    if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }),
                                        disclosure = !active,
                                    )
                                    MaintenanceRow.ICON -> SettingSwitchRow("显示桌面图标", launcherVisible) {
                                        LauncherIcon.setVisible(context, it)
                                        launcherVisible = LauncherIcon.isVisible(context)
                                    }
                                }
                            }
                        }
                        Ios27ListSection(title = "界面") {
                            MaterialPopupRow(
                                selected = appearance.material,
                                hideValue = appearance.native == null && popupMounted && lastPopupTarget == MaterialPopupTarget.SETTINGS,
                                onAnchorRect = { settingsAnchorRect = it },
                                onAnchorView = { settingsAnchorView = it },
                                onAnchorViewRelease = { if (settingsAnchorView === it) settingsAnchorView = null },
                                onClick = {
                                    if (appearance.native == null && settingsAnchorRect != Rect.Zero) popupMounted = true
                                    popupTarget = MaterialPopupTarget.SETTINGS
                                },
                            )
                        }
                        Ios27ListSection(title = "日志") {
                            SettingsListRows(listOf(false, true)) { export ->
                                if (export) Ios27ListRow(
                                    title = "导出日志",
                                    onClick = { saveLogLauncher.launch("soundbar-debug.log") },
                                ) else Ios27ListRow(
                                    title = "Hook 日志级别",
                                    detail = HookLogLevel.fromPriority(settings.hookLogLevel).title,
                                    onClick = { logInspectorVisible = true },
                                )
                            }
                        }
                        Ios27ListSection(title = "支持") {
                            Ios27ListRow(
                                title = "赞助",
                                onClick = { activity.startActivity(SponsorActivity.createIntent(activity)) },
                            )
                        }
                        Ios27ListSection(title = "关于") {
                            val colors = LocalIos27PageColors.current
                            SettingsListRows(listOf(
                                "模块版本" to BuildConfig.VERSION_NAME,
                                "系统" to "Android ${Build.VERSION.RELEASE}",
                                "系统版本" to Build.DISPLAY.removePrefix("${Build.MODEL}_"),
                                "设备型号" to "${Build.MANUFACTURER} ${Build.MODEL}",
                            )) { (title, value) ->
                                Ios27ListRow(title = title, trailing = {
                                    Text(value, color = colors.secondaryLabel, style = Ios27Tokens.Type.Body,
                                        textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 200.dp))
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsPageTheme(dark: Boolean, content: @Composable () -> Unit) {
    Ios27PageTheme(darkTheme = dark, surface = Ios27PageSurface.Grouped) {
        val colors = LocalIos27PageColors.current
        val standard = LocalSettingsAppearance.current.material.toGlassStandard()
        GlassTheme(standard = standard, darkTheme = dark,
            accentColor = colors.accent, backgroundColor = colors.page, content = content)
    }
}

@Composable
internal fun ConfigureSoundbarSystemBars(activity: ComponentActivity, dark: Boolean) {
    val colors = LocalIos27PageColors.current
    DisposableEffect(activity, dark) {
        val barStyle = if (dark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        activity.window.isNavigationBarContrastEnforced = false
        onDispose {}
    }
    DisposableEffect(activity, colors.page) {
        activity.window.setBackgroundDrawable(ColorDrawable(colors.page.toArgb()))
        onDispose {}
    }
}

private enum class MaterialPopupTarget { PANEL, SETTINGS }

private enum class MaintenanceRow { STATUS, ENABLED, ICON }
private enum class MaterialSectionRow { STYLE, TONE, DISPERSION, HIGHLIGHT }

private enum class PanelAdjustment(val title: String) {
    TONE("底色"),
    RADIUS("圆角"),
    LENGTH("长度"),
    POSITION("垂直位置"),
}

private data class SwitchSetting(val title: String, val checked: Boolean, val onCheckedChange: (Boolean) -> Unit)

@Composable
private fun PanelAdjustmentControls(
    adjustment: PanelAdjustment,
    settings: PanelSettings,
    onChange: (PanelSettings) -> Unit,
) {
    // Dragging only recomposes this group. Persist once on release instead of
    // blocking every drag frame with preferences, LSPosed IPC and notifyChange.
    var panelTone by remember(settings.liquidGlassMaterial, settings.tone, settings.liquidPanelTone) {
        mutableStateOf(if (settings.liquidGlassMaterial) settings.liquidPanelTone else settings.tone)
    }
    var panelDarkTone by remember(settings.liquidGlassMaterial, settings.darkTone, settings.liquidPanelDarkTone) {
        mutableStateOf(if (settings.liquidGlassMaterial) settings.liquidPanelDarkTone else settings.darkTone)
    }
    var sliderTone by remember(settings.liquidGlassMaterial, settings.nativeSliderTone, settings.liquidSliderTone) {
        mutableStateOf(if (settings.liquidGlassMaterial) settings.liquidSliderTone else settings.nativeSliderTone)
    }
    var sliderDarkTone by remember(settings.liquidGlassMaterial, settings.nativeSliderDarkTone, settings.liquidSliderDarkTone) {
        mutableStateOf(if (settings.liquidGlassMaterial) settings.liquidSliderDarkTone else settings.nativeSliderDarkTone)
    }
    var panelOpacity by remember(settings.liquidGlassMaterial, settings.nativePanelOpacity, settings.liquidPanelOpacity) {
        mutableStateOf(settings.panelTintOpacity())
    }
    var sliderOpacity by remember(settings.liquidGlassMaterial, settings.nativeSliderOpacity, settings.liquidSliderOpacity) {
        mutableStateOf(settings.sliderTintOpacity())
    }
    var radiusScale by remember(settings.radiusScale) { mutableStateOf(settings.radiusScale) }
    var lengthScale by remember(settings.lengthScale) { mutableStateOf(settings.lengthScale) }
    var portraitPosition by remember(settings.portraitPosition) { mutableStateOf(settings.portraitPosition) }
    var landscapePosition by remember(settings.landscapePosition) { mutableStateOf(settings.landscapePosition) }
    when (adjustment) {
        PanelAdjustment.TONE -> {
            val isLiquid = settings.liquidGlassMaterial
            val modeLabel = if (isLiquid) "液态玻璃" else "原生材质"
            val panelEnabled = settings.panelTintEnabled()
            val sliderEnabled = settings.sliderTintEnabled()
            Ios27ListSection(title = "面板 · $modeLabel") {
                val rows = if (panelEnabled) listOf(0, 1, 2, 3) else listOf(0)
                SettingsListRows(rows) { row ->
                    when (row) {
                        0 -> SettingSwitchRow("启用底色", panelEnabled) { enabled ->
                            onChange(if (isLiquid) settings.copy(liquidGlassTint = enabled) else settings.copy(nativePanelTint = enabled))
                        }
                        1 -> SettingsSlider(
                            title = "透明度", value = panelOpacity, defaultValue = PanelSettings.DEFAULT_TINT_OPACITY,
                            onValueChange = { panelOpacity = it },
                            onValueChangeFinished = {
                                onChange(if (isLiquid) settings.copy(liquidPanelOpacity = panelOpacity) else settings.copy(nativePanelOpacity = panelOpacity))
                            },
                            onReset = {
                                panelOpacity = PanelSettings.DEFAULT_TINT_OPACITY
                                onChange(if (isLiquid) settings.copy(liquidPanelOpacity = PanelSettings.DEFAULT_TINT_OPACITY) else settings.copy(nativePanelOpacity = PanelSettings.DEFAULT_TINT_OPACITY))
                            },
                        )
                        2 -> SettingsSlider(
                            title = "浅色模式", value = (panelTone + 1f) / 2f,
                            onValueChange = { panelTone = it * 2f - 1f },
                            onValueChangeFinished = {
                                onChange(if (isLiquid) settings.copy(liquidPanelTone = panelTone) else settings.copy(tone = panelTone))
                            },
                            onReset = {
                                panelTone = 0f
                                onChange(if (isLiquid) settings.copy(liquidPanelTone = 0f) else settings.copy(tone = 0f))
                            },
                        )
                        else -> SettingsSlider(
                            title = "深色模式", value = (panelDarkTone + 1f) / 2f,
                            onValueChange = { panelDarkTone = it * 2f - 1f },
                            onValueChangeFinished = {
                                onChange(if (isLiquid) settings.copy(liquidPanelDarkTone = panelDarkTone) else settings.copy(darkTone = panelDarkTone))
                            },
                            onReset = {
                                panelDarkTone = 0f
                                onChange(if (isLiquid) settings.copy(liquidPanelDarkTone = 0f) else settings.copy(darkTone = 0f))
                            },
                        )
                    }
                }
            }
            Ios27ListSection(title = "音量条与快捷按钮 · $modeLabel") {
                val rows = if (sliderEnabled) listOf(0, 1, 2, 3) else listOf(0)
                SettingsListRows(rows) { row ->
                    when (row) {
                        0 -> SettingSwitchRow("启用底色", sliderEnabled) { enabled ->
                            onChange(if (isLiquid) settings.copy(liquidSliderTint = enabled) else settings.copy(nativeSliderTint = enabled))
                        }
                        1 -> SettingsSlider(
                            title = "透明度", value = sliderOpacity, defaultValue = PanelSettings.DEFAULT_TINT_OPACITY,
                            onValueChange = { sliderOpacity = it },
                            onValueChangeFinished = {
                                onChange(if (isLiquid) settings.copy(liquidSliderOpacity = sliderOpacity) else settings.copy(nativeSliderOpacity = sliderOpacity))
                            },
                            onReset = {
                                sliderOpacity = PanelSettings.DEFAULT_TINT_OPACITY
                                onChange(if (isLiquid) settings.copy(liquidSliderOpacity = PanelSettings.DEFAULT_TINT_OPACITY) else settings.copy(nativeSliderOpacity = PanelSettings.DEFAULT_TINT_OPACITY))
                            },
                        )
                        2 -> SettingsSlider(
                            title = "浅色模式", value = (sliderTone + 1f) / 2f,
                            onValueChange = { sliderTone = it * 2f - 1f },
                            onValueChangeFinished = {
                                onChange(if (isLiquid) settings.copy(liquidSliderTone = sliderTone) else settings.copy(nativeSliderTone = sliderTone))
                            },
                            onReset = {
                                sliderTone = 0f
                                onChange(if (isLiquid) settings.copy(liquidSliderTone = 0f) else settings.copy(nativeSliderTone = 0f))
                            },
                        )
                        else -> SettingsSlider(
                            title = "深色模式", value = (sliderDarkTone + 1f) / 2f,
                            onValueChange = { sliderDarkTone = it * 2f - 1f },
                            onValueChangeFinished = {
                                onChange(if (isLiquid) settings.copy(liquidSliderDarkTone = sliderDarkTone) else settings.copy(nativeSliderDarkTone = sliderDarkTone))
                            },
                            onReset = {
                                sliderDarkTone = 0f
                                onChange(if (isLiquid) settings.copy(liquidSliderDarkTone = 0f) else settings.copy(nativeSliderDarkTone = 0f))
                            },
                        )
                    }
                }
            }
        }
        PanelAdjustment.RADIUS -> Ios27ListSection {
            SettingsSlider(
                title = "面板圆角", value = radiusScale, defaultValue = 1f,
                onValueChange = { radiusScale = it },
                onValueChangeFinished = { onChange(settings.copy(radiusScale = radiusScale)) },
                onReset = { radiusScale = 1f; onChange(settings.copy(radiusScale = 1f)) },
            )
        }
        PanelAdjustment.LENGTH -> Ios27ListSection {
            SettingsSlider(
                title = "音量条长度", value = ((lengthScale - 1f) / 0.4f + 0.5f).coerceIn(0f, 1f),
                onValueChange = { lengthScale = 1f + (it - 0.5f) * 0.4f },
                onValueChangeFinished = { onChange(settings.copy(lengthScale = lengthScale)) },
                onReset = { lengthScale = 1f; onChange(settings.copy(lengthScale = 1f)) },
            )
        }
        PanelAdjustment.POSITION -> Ios27ListSection {
            SettingsListRows(listOf(false, true)) { landscape ->
                if (landscape) {
                    SettingsSlider(
                        title = "横屏垂直位置", value = (landscapePosition + 1f) / 2f,
                        onValueChange = { landscapePosition = it * 2f - 1f },
                        onValueChangeFinished = { onChange(settings.copy(landscapePosition = landscapePosition)) },
                        onReset = { landscapePosition = 0f; onChange(settings.copy(landscapePosition = 0f)) },
                    )
                } else {
                    SettingsSlider(
                        title = "竖屏垂直位置", value = (portraitPosition + 1f) / 2f,
                        onValueChange = { portraitPosition = it * 2f - 1f },
                        onValueChangeFinished = { onChange(settings.copy(portraitPosition = portraitPosition)) },
                        onReset = { portraitPosition = 0f; onChange(settings.copy(portraitPosition = 0f)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialPopupValue(selected: MaterialStyle, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = selected.title,
            style = Ios27Tokens.Type.Body,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
        Ios27IndicatorGlyph(
            variant = Ios27IndicatorVariant.PopupMenu,
            color = color,
        )
    }
}

@Composable
private fun MaterialPopupRow(
    selected: MaterialStyle,
    hideValue: Boolean = false,
    onAnchorRect: (Rect) -> Unit,
    onAnchorView: (View) -> Unit,
    onAnchorViewRelease: (View) -> Unit,
    onClick: () -> Unit,
) {
    val colors = LocalIos27PageColors.current
    val nativeSession = LocalSettingsAppearance.current.native
    Ios27ListRow(
        title = "材质",
        disclosure = false,
        onClick = onClick,
        trailing = {
            Box(
                modifier = Modifier.onGloballyPositioned { onAnchorRect(it.boundsInWindow()) },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.runtime.key(nativeSession) {
                    AndroidView(
                        factory = { View(nativeSession?.context ?: it) },
                        modifier = Modifier.matchParentSize(),
                        update = onAnchorView,
                        onRelease = onAnchorViewRelease,
                    )
                }
                MaterialPopupValue(
                    selected = selected,
                    color = colors.secondaryLabel,
                    modifier = Modifier.graphicsLayer { alpha = if (hideValue) 0f else 1f },
                )
            }
        },
    )
}

@Composable
private fun MaterialSection(
    settings: PanelSettings,
    hideMaterialValue: Boolean,
    onChange: (PanelSettings) -> Unit,
    onMaterialAnchorRect: (Rect) -> Unit,
    onMaterialAnchorView: (View) -> Unit,
    onMaterialAnchorViewRelease: (View) -> Unit,
    onOpenMaterialMenu: () -> Unit,
    onOpenTone: () -> Unit,
) {
    var dispersion by remember(settings.dispersion) { mutableStateOf(settings.dispersion) }
    val toneDetail = when {
        !settings.panelTintEnabled() && !settings.sliderTintEnabled() -> "已关闭"
        !settings.panelTintEnabled() -> "仅音量条"
        !settings.sliderTintEnabled() -> "仅面板"
        else -> null
    }
    val rows = buildList {
        add(MaterialSectionRow.STYLE)
        add(MaterialSectionRow.TONE)
        if (settings.materialStyle() != MaterialStyle.COLOR_OS_17) add(MaterialSectionRow.DISPERSION)
        if (settings.materialStyle() == MaterialStyle.COLOR_OS_17) add(MaterialSectionRow.HIGHLIGHT)
    }
    Ios27ListSection(title = "材质") {
        SettingsListRows(rows) { row ->
            when (row) {
                MaterialSectionRow.STYLE -> MaterialPopupRow(
                    selected = settings.materialStyle(),
                    hideValue = hideMaterialValue,
                    onAnchorRect = onMaterialAnchorRect,
                    onAnchorView = onMaterialAnchorView,
                    onAnchorViewRelease = onMaterialAnchorViewRelease,
                    onClick = onOpenMaterialMenu,
                )
                MaterialSectionRow.TONE -> Ios27ListRow(
                    title = "底色",
                    detail = toneDetail,
                    onClick = onOpenTone,
                )
                MaterialSectionRow.DISPERSION -> SettingsSlider(
                    title = "色散",
                    value = dispersion,
                    defaultValue = PanelSettings.DEFAULT_DISPERSION,
                    onValueChange = { dispersion = it },
                    onValueChangeFinished = { onChange(settings.copy(dispersion = dispersion)) },
                    onReset = {
                        dispersion = PanelSettings.DEFAULT_DISPERSION
                        onChange(settings.copy(dispersion = PanelSettings.DEFAULT_DISPERSION))
                    },
                )
                MaterialSectionRow.HIGHLIGHT -> SettingSwitchRow(
                    title = "流光轮廓",
                    checked = settings.borderHighlight,
                ) { onChange(settings.copy(borderHighlight = it)) }
            }
        }
    }
}

@Composable
private fun AppearanceSection(
    settings: PanelSettings,
    lifecycle: Lifecycle,
    onChange: (PanelSettings) -> Unit,
) {
    val context = LocalContext.current
    var gameScopeReady by remember { mutableStateOf(ActivationStatus.hasGameScope()) }
    LaunchedEffect(gameScopeReady, lifecycle) {
        if (gameScopeReady) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (!gameScopeReady) {
                gameScopeReady = ActivationStatus.hasGameScope()
                if (gameScopeReady) break
                delay(2_000L)
            }
        }
    }
    Ios27ListSection(title = "显示") {
        val items = listOf(
            SwitchSetting("禁用音量条粗细效果", !settings.autoThin) { onChange(settings.copy(autoThin = !it)) },
            SwitchSetting("隐藏音量名称", settings.hideLabels) { onChange(settings.copy(hideLabels = it)) },
            SwitchSetting("关闭游戏时的自动多应用音量条", settings.hideMultiAppVolume) { onChange(settings.copy(hideMultiAppVolume = it)) },
            SwitchSetting("音量条显示在左侧", settings.leftSide) { onChange(settings.copy(leftSide = it)) },
            SwitchSetting("禁止应用覆盖系统音量条", settings.blockAppVolume) {
                onChange(settings.copy(blockAppVolume = it))
                if (it) Toast.makeText(context, "首次使用请在 LSPosed 勾选系统框架（system）并重启手机", Toast.LENGTH_LONG).show()
            },
        )
        SettingsListRows(items) { row ->
            SettingSwitchRow(row.title, row.checked, row.onCheckedChange)
        }
    }
    if (!gameScopeReady) {
        Ios27ListSection(title = "游戏内音量条") {
            Ios27ListRow(
                title = "授权游戏助手作用域",
                detail = "授权后，游戏内音量条才能使用模块效果，并支持隐藏自动多应用音量条",
                onClick = {
                    ActivationStatus.requestGameScope(context) { error ->
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            gameScopeReady = ActivationStatus.hasGameScope()
                            if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SettingsSlider(
    title: String,
    value: Float,
    defaultValue: Float = 0.5f,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = LocalIos27PageColors.current
    Column(verticalArrangement = Arrangement.spacedBy((-8).dp)) {
        Ios27ListRow(title = title, trailing = {
            Text(
                text = if (value == defaultValue) "默认" else "还原",
                style = Ios27Tokens.Type.Body,
                color = if (value == defaultValue) colors.secondaryLabel else colors.accent,
                modifier = Modifier.ios27PressedClickable(
                    shape = RectangleShape, enabled = value != defaultValue, onClick = onReset,
                ),
            )
        })
        if (LocalSettingsAppearance.current.native != null) {
            NativeSettingsSlider(title, value, onValueChange, onValueChangeFinished)
        } else {
            val backdrop = if (colors.group.alpha < 1f) null else rememberCanvasBackdrop { drawRect(colors.group) }
            GlassSlider(
                value = value, backdrop = backdrop,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Ios27Tokens.RowPadding.dp)
                    .heightIn(min = Ios27Tokens.RowHeight.dp).semantics { contentDescription = title },
                onValueChange = onValueChange, onValueChangeFinished = onValueChangeFinished,
            )
        }
    }
}

@Composable
internal fun <T> SettingsListRows(
    items: List<T>,
    showSeparator: (Int) -> Boolean = { true },
    row: @Composable (T) -> Unit,
) {
    val separator = LocalIos27PageColors.current.separator
    // Keep framework row geometry and first/last corner masks. Center the 2dp
    // divider on the shared row edge instead of painting it inside the next row.
    Ios27ListRows(items.withIndex().toList(), showSeparator = { false }) { (index, item) ->
        Box(Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            if (index > 0 && showSeparator(index)) {
                val inset = Ios27Tokens.SeparatorInset.dp.toPx()
                val thickness = Ios27Tokens.SeparatorRenderHeight.dp.toPx()
                drawRect(
                    separator,
                    topLeft = Offset(inset, -thickness / 2f),
                    size = Size((size.width - 2f * inset).coerceAtLeast(0f), thickness),
                )
            }
        }) {
            row(item)
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    if (LocalSettingsAppearance.current.native != null) {
        Ios27ListRow(title, onClick = { onCheckedChange(!checked) }, disclosure = false,
            trailing = { NativeSettingsSwitch(title, checked, onCheckedChange) })
        return
    }
    val colors = LocalIos27PageColors.current
    val backdrop = if (colors.group.alpha < 1f) null else rememberCanvasBackdrop { drawRect(colors.group) }
    val light = colors.page != Ios27Tokens.PageDark
    Ios27ListRow(title, trailing = {
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            backdrop = backdrop,
            darkTheme = !light,
            modifier = Modifier.semantics {
                contentDescription = title
            },
        )
    })
}
