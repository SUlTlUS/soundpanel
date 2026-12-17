package dev.glass.soundbar

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.liquidglass.GlassGlyph
import dev.liquidglass.GlassGlyphRole
import dev.liquidglass.GlassGlyphs
import dev.liquidglass.GlassStandard
import dev.liquidglass.coloros17.ColorOs17NavigationItem
import dev.liquidglass.coloros17.ColorOs17SettingsComponents
import dev.liquidglass.coui.CouiBottomSheet
import dev.liquidglass.coui.CouiMenuItem
import dev.liquidglass.coui.CouiNativeTheme
import dev.liquidglass.coui.CouiPopupListWindow
import dev.liquidglass.coui.CouiSessionState
import dev.liquidglass.coui.LocalCouiSessionState
import dev.liquidglass.ios27.Ios27ListRow
import dev.liquidglass.ios27.Ios27PageTheme
import dev.liquidglass.ios27.Ios27Tokens
import dev.liquidglass.ios27.LocalIos27PageColors
import kotlin.math.roundToInt

internal fun MaterialStyle.toGlassStandard(): GlassStandard = when (this) {
    MaterialStyle.IOS_26 -> GlassStandard.Ios26
    MaterialStyle.COLOR_OS_17, MaterialStyle.IOS_27 -> GlassStandard.Ios27
}

internal data class SettingsAppearanceState(
    val material: MaterialStyle,
    val native: ColorOs17SettingsComponents?,
    val onMaterialChange: (MaterialStyle) -> Unit,
) {
    val liquidGlass: Boolean get() = material != MaterialStyle.COLOR_OS_17
}

internal val LocalSettingsAppearance = staticCompositionLocalOf<SettingsAppearanceState> {
    error("SettingsAppearanceHost is required")
}

@Composable
internal fun SettingsAppearanceHost(activity: ComponentActivity, content: @Composable () -> Unit) {
    val pageState = rememberSaveableStateHolder()
    var material by remember { mutableStateOf(AppAppearance.material(activity)) }
    val dark = isSystemInDarkTheme()
    val liquidGlass = material != MaterialStyle.COLOR_OS_17
    var hasShownContent by remember { mutableStateOf(liquidGlass) }
    val changeMaterial: (MaterialStyle) -> Unit = { next ->
        AppAppearance.setMaterial(activity, next)
        material = next
    }
    if (liquidGlass) {
        hasShownContent = true
        CompositionLocalProvider(
            LocalSettingsAppearance provides SettingsAppearanceState(material, null, changeMaterial),
            LocalCouiSessionState provides CouiSessionState.Loading,
        ) {
            pageState.SaveableStateProvider("settings") { content() }
        }
    } else {
        CouiNativeTheme(dark = dark, enforceSystemDensity = false) {
            val state = CouiNativeTheme.sessionState
            val activeSession = (state as? CouiSessionState.Ready)?.session
            val failure = (state as? CouiSessionState.Unavailable)?.error
            val showContent = activeSession != null || (failure == null && hasShownContent)
            if (showContent) hasShownContent = true
            CompositionLocalProvider(
                LocalSettingsAppearance provides SettingsAppearanceState(material, activeSession, changeMaterial),
            ) {
                if (showContent) {
                    pageState.SaveableStateProvider("settings") { content() }
                } else {
                    Ios27PageTheme(darkTheme = dark) {
                        val colors = LocalIos27PageColors.current
                        if (failure == null) {
                            Box(Modifier.fillMaxSize().background(colors.page))
                        } else {
                            Column(Modifier.fillMaxSize().background(colors.page).safeDrawingPadding().padding(16.dp)) {
                                Text(
                                    "无法调用 ColorOS 17 原组件：\n${ColorOs17SettingsComponents.failure(failure)}",
                                    color = colors.label,
                                )
                                Ios27ListRow("使用液态玻璃", onClick = { changeMaterial(MaterialStyle.IOS_27) })
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The container only hosts foreign Views or an explicit error; it never draws replacement controls. */
@Composable
private fun NativeSettingsControl(
    session: ColorOs17SettingsComponents,
    modifier: Modifier = Modifier,
    create: () -> Result<View>,
    update: (View) -> Result<Unit> = { Result.success(Unit) },
) {
    key(session) {
        AndroidView(
            modifier = modifier,
            factory = { host ->
                FrameLayout(host).apply {
                    clipChildren = false
                    clipToPadding = false
                    create().onSuccess { view ->
                        tag = view
                        addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.CENTER))
                    }.onFailure { showNativeFailure(it) }
                }
            },
            update = { root ->
                (root.tag as? View)?.let { view -> update(view).onFailure { root.showNativeFailure(it) } }
            },
            onRelease = { it.removeAllViews() },
        )
    }
}

private fun FrameLayout.showNativeFailure(error: Throwable) {
    tag = null
    removeAllViews()
    addView(TextView(context).apply {
        text = "原组件不可用：${ColorOs17SettingsComponents.failure(error)}"
    })
}

@Composable
internal fun NativeSettingsSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val session = LocalSettingsAppearance.current.native!!
    val callback = rememberUpdatedState(onChange)
    NativeSettingsControl(session, Modifier.wrapContentSize(), create = {
        session.createSwitch(checked) { callback.value(it) }.onSuccess { it.contentDescription = title }
    }, update = { view ->
        // Programmatic state synchronization must not save settings or trigger a second toggle.
        (view as CompoundButton).apply {
            setOnCheckedChangeListener(null)
            isChecked = checked
            setOnCheckedChangeListener { _, value -> callback.value(value) }
        }
        Result.success(Unit)
    })
}

@Composable
internal fun NativeSettingsSlider(title: String, value: Float, onChange: (Float) -> Unit, onFinished: () -> Unit) {
    val session = LocalSettingsAppearance.current.native!!
    val change = rememberUpdatedState(onChange)
    val finished = rememberUpdatedState(onFinished)
    val progress = (value * 1000).roundToInt().coerceIn(0, 1000)
    NativeSettingsControl(session, Modifier.fillMaxWidth()
        .padding(horizontal = Ios27Tokens.RowPadding.dp).heightIn(min = 52.dp), create = {
        session.createSlider(1000, progress, { change.value(it / 1000f) }, { finished.value() })
            .onSuccess { it.contentDescription = title }
    }, update = { session.updateSlider(it, progress) })
}

@Composable
internal fun NativeSettingsTabBar(selected: Int, onSelected: (Int) -> Unit, onRestart: () -> Unit, modifier: Modifier) {
    val session = LocalSettingsAppearance.current.native!!
    val resources = LocalResources.current
    val select = rememberUpdatedState(onSelected)
    val restart = rememberUpdatedState(onRestart)
    val outlined = remember(resources) {
        SettingsTab.entries.map { BitmapDrawable(resources, renderGlassGlyphBitmap(resources, it.glyph(), filled = false)) }
    }
    val filled = remember(resources) {
        SettingsTab.entries.map { BitmapDrawable(resources, renderGlassGlyphBitmap(resources, it.glyph(), filled = true)) }
    }
    val refreshIcon = remember(resources) {
        BitmapDrawable(resources, renderGlassGlyphBitmap(resources, GlassGlyphs.refresh, filled = false, tint = Color.WHITE))
    }
    // Navigation already contributes 16dp on each side; the circular action has none.
    Row(modifier.widthIn(max = Ios27Tokens.ReadableWidth.dp).fillMaxWidth()
        .padding(end = Ios27Tokens.RowPadding.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.CenterHorizontally),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        NativeSettingsControl(session, Modifier.weight(1f, fill = false).wrapContentHeight(), create = {
            session.createNavigation(SettingsTab.entries.mapIndexed { index, tab ->
                ColorOs17NavigationItem(index + 1, tab.label, if (index == selected) filled[index] else outlined[index])
            }, selected + 1) { select.value(it - 1) }
        }, update = { view ->
            session.updateNavigation(view, selected + 1).map {
                tintNativeNavigationIcons(view, selected, outlined, filled)
            }
        })
        NativeSettingsControl(session, Modifier.size(62.dp), create = {
            session.createFloatingActionButton("重启作用域", refreshIcon) { restart.value() }
        })
    }
}

/** COUI updates title state colors but leaves caller-supplied Drawable state unchanged. */
private fun tintNativeNavigationIcons(
    navigation: View,
    selected: Int,
    outlined: List<Drawable>,
    filled: List<Drawable>,
) {
    fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) repeat(view.childCount) { yieldAll(descendants(view.getChildAt(it))) }
    }
    SettingsTab.entries.forEachIndexed { index, tab ->
        val item = navigation.findViewById<View>(index + 1) ?: return@forEachIndexed
        val views = descendants(item).toList()
        val title = views.filterIsInstance<TextView>().firstOrNull { it.text.toString() == tab.label }
            ?: return@forEachIndexed
        val icon = views.filterIsInstance<ImageView>().firstOrNull() ?: return@forEachIndexed
        icon.setImageDrawable(if (index == selected) filled[index] else outlined[index])
        icon.imageTintList = title.textColors
    }
}

private fun renderGlassGlyphBitmap(resources: Resources, glyph: GlassGlyph, filled: Boolean, tint: Int = Color.BLACK): Bitmap {
    val sizePx = (24f * resources.displayMetrics.density).roundToInt().coerceAtLeast(24)
    val bitmap = Bitmap.createBitmap(resources.displayMetrics, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(sizePx / 24f, sizePx / 24f)
    val lineWidth = if (filled) 2.2f else 1.8f

    fun strokePaint(width: Float, clear: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        if (clear) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) else color = tint
    }

    fun fillPaint(clear: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        if (clear) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) else color = tint
    }

    val solidFill = fillPaint()
    if (filled) {
        for (shape in glyph.shapes) {
            if (shape.role == GlassGlyphRole.Body) {
                canvas.drawPath(shape.path.asAndroidPath(), solidFill)
            }
        }
    }
    val detailFill = fillPaint(clear = filled)
    val detailStroke = strokePaint(1.8f, clear = filled)
    for (shape in glyph.shapes) {
        if (shape.role != GlassGlyphRole.Detail) continue
        canvas.drawPath(shape.path.asAndroidPath(), if (shape.solid) detailFill else detailStroke)
    }
    val bodyStroke = strokePaint(1.8f)
    val lineStroke = strokePaint(lineWidth)
    for (shape in glyph.shapes) {
        if (shape.role == GlassGlyphRole.Detail) continue
        val path = shape.path.asAndroidPath()
        if (shape.solid && shape.role == GlassGlyphRole.Line) {
            val center = shape.path.getBounds().center
            canvas.save()
            canvas.scale(lineWidth / 1.8f, lineWidth / 1.8f, center.x, center.y)
            canvas.drawPath(path, solidFill)
            canvas.restore()
        } else {
            canvas.drawPath(
                path,
                when {
                    shape.solid -> solidFill
                    shape.role == GlassGlyphRole.Line -> lineStroke
                    else -> bodyStroke
                },
            )
        }
    }
    return bitmap
}

@Composable
internal fun NativeCouiBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val hostActivity = findComponentActivity(LocalContext.current)
    val parentComposition = rememberCompositionContext()
    val latestContent = rememberUpdatedState(content)
    val latestModifier = rememberUpdatedState(modifier)
    CouiBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        blurBackground = true,
        isShowInMaxHeight = false,
        contentViewFactory = {
            Result.success(
                ComposeView(hostActivity).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                    setParentCompositionContext(parentComposition)
                    setViewTreeLifecycleOwner(hostActivity)
                    setViewTreeViewModelStoreOwner(hostActivity)
                    setViewTreeSavedStateRegistryOwner(hostActivity)
                    setContent {
                        Box(latestModifier.value, content = latestContent.value)
                    }
                },
            )
        },
    )
}

@Composable
internal fun NativeMaterialPopupMenu(
    expanded: Boolean,
    anchorView: View?,
    selected: MaterialStyle,
    onSelect: (MaterialStyle) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val items = remember(selected) {
        MaterialStyle.entries.mapIndexed { index, style ->
            CouiMenuItem(
                id = index,
                title = style.title,
                checkable = true,
                checked = style == selected,
            )
        }
    }
    CouiPopupListWindow(
        expanded = expanded && anchorView != null && anchorView.isAttachedToWindow,
        anchorView = anchorView,
        items = items,
        onItemClick = { id ->
            MaterialStyle.entries.getOrNull(id)?.let(onSelect)
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest,
        onError = { error ->
            android.util.Log.w("GlassSoundbar", "COUI popup failed", error)
            onDismissRequest()
        },
    )
}

private tailrec fun findComponentActivity(context: Context): ComponentActivity = when (context) {
    is ComponentActivity -> context
    is ContextWrapper -> findComponentActivity(context.baseContext)
    else -> error("ComponentActivity host is required")
}
