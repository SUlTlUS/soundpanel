package dev.glass.soundbar

import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.drawable.Drawable
import android.view.View
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.IdentityHashMap
import java.util.WeakHashMap
import kotlin.math.min

/** Real-time AGSL optical renderer for SystemUI volume panel surfaces (iOS 26 & iOS 27). */
internal object NativeLiquidGlass {
    private data class ShaderState(
        val style: LiquidGlassStyle,
        val role: LiquidGlassSurfaceRole,
        val w: Float,
        val h: Float,
        val radius: Float,
        val density: Float,
        val night: Boolean,
        val amount: Float,
        val tone: Float,
        val highlightEnabled: Boolean,
        val tintEnabled: Boolean,
        val dispersion: Float,
        val opacityScale: Float,
    )

    private class Renderer(
        val node: RenderNode = RenderNode("SoundbarLiquidGlass"),
    ) {
        private var shader26: RuntimeShader? = null
        private var shader27: RuntimeShader? = null
        var failed26: Boolean = false
        var failed27: Boolean = false
        var lastState: ShaderState? = null

        fun obtainShader(style: LiquidGlassStyle): RuntimeShader? = when (style) {
            LiquidGlassStyle.IOS26 -> {
                if (failed26) null
                else shader26 ?: runCatching { RuntimeShader(LiquidGlassIos26Shader) }
                    .onFailure {
                        failed26 = true
                        ModuleDebugLog.e("GlassSoundbar", "iOS 26 shader compile failed", it)
                    }.getOrNull()?.also { shader26 = it }
            }
            LiquidGlassStyle.IOS27 -> {
                if (failed27) null
                else shader27 ?: runCatching { RuntimeShader(LiquidGlassIos27Shader) }
                    .onFailure {
                        failed27 = true
                        ModuleDebugLog.e("GlassSoundbar", "iOS 27 shader compile failed", it)
                    }.getOrNull()?.also { shader27 = it }
            }
        }

        fun markFailed(style: LiquidGlassStyle) {
            lastState = null
            when (style) {
                LiquidGlassStyle.IOS26 -> failed26 = true
                LiquidGlassStyle.IOS27 -> failed27 = true
            }
        }
    }

    private class SavedConfig(
        val proxy: Any,
        val config: Any,
        val original: NativeSurfacePreset,
        val stroke: Any?,
        val optics: Any?,
        val innerShadow: Any?,
        val hasPlatformLight: Boolean,
        var activePreset: NativeSurfacePreset,
    )

    private class SurfaceTarget(
        var host: WeakReference<View>,
        val proxy: Any,
        val config: Any,
        var role: LiquidGlassSurfaceRole,
        var style: LiquidGlassStyle,
        var tone: Float,
        var highlightEnabled: Boolean,
        var tintEnabled: Boolean,
        var fixedRadius: Float?,
        val manageConfig: Boolean,
        var dispersion: Float = PanelSettings.DEFAULT_DISPERSION,
        var opacityScale: Float = 1f,
    )

    private val renderers = WeakHashMap<Drawable, Renderer>()
    private val savedConfigs = IdentityHashMap<Any, SavedConfig>()
    private val targets = WeakHashMap<Drawable, SurfaceTarget>()
    private val blurAmountMethods = IdentityHashMap<Class<*>, Method>()
    private val drawing = ThreadLocal<Boolean>()

    private fun readBlurAmount(proxy: Any): Float = runCatching {
        val method = blurAmountMethods.getOrPut(proxy.javaClass) {
            var type: Class<*>? = proxy.javaClass
            var found: Method? = null
            while (type != null && found == null) {
                found = type.declaredMethods.firstOrNull { it.name == "getBlurAmount" && it.parameterCount == 0 }
                type = type.superclass
            }
            checkNotNull(found) { "getBlurAmount missing on ${proxy.javaClass.name}" }.apply { isAccessible = true }
        }
        (method.invoke(proxy) as? Float)?.coerceIn(0f, 1f) ?: 1f
    }.getOrDefault(1f)

    fun originalPreset(config: Any): NativeSurfacePreset? = savedConfigs[config]?.original

    fun attach(
        host: View,
        drawable: Drawable,
        role: LiquidGlassSurfaceRole,
        style: LiquidGlassStyle,
        tone: Float,
        highlightEnabled: Boolean,
        tintEnabled: Boolean = true,
        fixedRadius: Float? = null,
        manageConfig: Boolean = true,
        dispersion: Float = PanelSettings.DEFAULT_DISPERSION,
        opacityScale: Float = 1f,
    ): Boolean {
        if (drawable.javaClass.simpleName != "AutoBlurDrawable") return false
        return runCatching {
            val proxy = runCatching { Reflect.call(drawable, "getViewBlurProxy") }.getOrNull() ?: return@runCatching false
            val config = runCatching { Reflect.call(proxy, "getBlurConfig") }.getOrNull() ?: return@runCatching false
            if (manageConfig) {
                val targetBlur = LiquidGlassParams.blurRadius(role, style)
                val saved = savedConfigs.getOrPut(config) {
                    val onePlus15 = DeviceProfile.current == DeviceProfile.ONEPLUS_15
                    val stroke = if (onePlus15) runCatching { Reflect.call(config, "getGradientStrokeLineParam") }.getOrNull() else null
                    val optics = if (onePlus15) runCatching { Reflect.call(config, "getOpticsParams") }.getOrNull() else null
                    val innerShadow = if (onePlus15) runCatching { Reflect.call(config, "getInnerShadowParams") }.getOrNull() else null
                    val original = NativeSurfacePreset.capture(config)
                    val clearMix = clearMixConfig(proxy.javaClass.classLoader)
                    SavedConfig(
                        proxy = proxy,
                        config = config,
                        original = original,
                        stroke = stroke,
                        optics = optics,
                        innerShadow = innerShadow,
                        hasPlatformLight = onePlus15,
                        activePreset = original.liquidGlass(clearMix, targetBlur),
                    )
                }
                val clearMix = clearMixConfig(proxy.javaClass.classLoader)
                saved.activePreset = saved.original.liquidGlass(clearMix, targetBlur)
                if (applyLiquidConfig(saved)) {
                    Reflect.call(proxy, "applyBlurConfig")
                }
                clearProxyPlatformShader(proxy)
            }
            val existing = targets[drawable]
            if (existing != null) {
                existing.host = WeakReference(host)
                existing.role = role
                existing.style = style
                existing.tone = tone
                existing.highlightEnabled = highlightEnabled
                existing.tintEnabled = tintEnabled
                existing.fixedRadius = fixedRadius
                existing.dispersion = dispersion
                existing.opacityScale = opacityScale
            } else {
                targets[drawable] = SurfaceTarget(
                    host = WeakReference(host),
                    proxy = proxy,
                    config = config,
                    role = role,
                    style = style,
                    tone = tone,
                    highlightEnabled = highlightEnabled,
                    tintEnabled = tintEnabled,
                    fixedRadius = fixedRadius,
                    manageConfig = manageConfig,
                    dispersion = dispersion,
                    opacityScale = opacityScale,
                )
            }
            renderers[drawable]?.lastState = null
            true
        }.onFailure { error ->
            ModuleDebugLog.e("GlassSoundbar", "LiquidGlass attach failed role=$role", error)
        }.getOrDefault(false)
    }

    fun attachSlider(slider: View, settings: PanelSettings) {
        val tone = settings.sliderToneFor(slider.context)
        val tintEnabled = settings.sliderTintEnabled()
        val opacityScale = settings.sliderTintAlphaScale()
        findAutoBlurDrawable(slider)?.let { track ->
            attach(
                host = slider,
                drawable = track,
                role = LiquidGlassSurfaceRole.SLIDER_TRACK,
                style = settings.glassStyle,
                tone = tone,
                highlightEnabled = true,
                tintEnabled = tintEnabled,
                dispersion = settings.dispersion,
                opacityScale = opacityScale,
            )
        }
        if (DeviceProfile.current == DeviceProfile.ONEPLUS_15) {
            (Reflect.field(slider, "mProgressBlurDrawable") as? Drawable)?.let { progress ->
                attach(
                    host = slider,
                    drawable = progress,
                    role = LiquidGlassSurfaceRole.SLIDER_PROGRESS,
                    style = settings.glassStyle,
                    tone = tone,
                    highlightEnabled = true,
                    tintEnabled = tintEnabled,
                    dispersion = settings.dispersion,
                    opacityScale = opacityScale,
                )
            }
        }
    }

    fun attachButton(button: View, settings: PanelSettings) {
        val drawable = findAutoBlurDrawable(button) ?: return
        attach(
            host = button,
            drawable = drawable,
            role = LiquidGlassSurfaceRole.BUTTON,
            style = settings.glassStyle,
            tone = settings.sliderToneFor(button.context),
            highlightEnabled = true,
            tintEnabled = settings.sliderTintEnabled(),
            dispersion = settings.dispersion,
            opacityScale = settings.sliderTintAlphaScale(),
        )
    }

    fun attachCollapsedSurfaces(native: Any, settings: PanelSettings) {
        if (!settings.enabled || !settings.liquidGlassMaterial) {
            restoreAll()
            return
        }
        runCatching {
            val interactor = Reflect.field(native, "volumeInteractor")
            val adapter = Reflect.field(native, "volumeListAdapter")
            val rows = (listOfNotNull(interactor?.let { Reflect.call(it, "getActiveRow") }) +
                ((adapter?.let { Reflect.call(it, "getSideShowList") } as? List<*>) ?: emptyList<Any?>()))
                .filterNotNull()
                .distinct()
            rows.forEach { row ->
                (Reflect.call(row, "getSlider") as? View)?.let { attachSlider(it, settings) }
            }
        }.onFailure { ModuleDebugLog.w("GlassSoundbar", "Collapsed slider LiquidGlass attach failed", it) }
        runCatching {
            (Reflect.field(native, "mMoreRowStreamLl") as? View)?.let { attachButton(it, settings) }
            (Reflect.field(native, "mAppVolumeAdjustFl") as? View)?.let { attachButton(it, settings) }
            NativeActions.actionFrames(native).forEach { attachButton(it, settings) }
        }.onFailure { ModuleDebugLog.w("GlassSoundbar", "Collapsed stock button LiquidGlass attach failed", it) }
    }

    fun restoreAfterNativeRefresh(config: Any): Boolean {
        val saved = savedConfigs[config] ?: return false
        val stillManaged = targets.values.any { it.manageConfig && it.config === config }
        if (!stillManaged) return false
        return runCatching {
            val changed = applyLiquidConfig(saved)
            if (changed) {
                Reflect.call(saved.proxy, "applyBlurConfig")
            }
            clearProxyPlatformShader(saved.proxy)
            true
        }.onFailure { ModuleDebugLog.e("GlassSoundbar", "LiquidGlass refresh restore failed", it) }
            .getOrDefault(false)
    }

    private fun resolveCallbackView(drawable: Drawable): View? {
        var cb: Drawable.Callback? = drawable.callback
        var hops = 0
        while (cb is Drawable && hops < 6) {
            cb = cb.callback
            hops++
        }
        return cb as? View
    }

    fun draw(drawable: Drawable, canvas: Canvas, drawOriginal: (Canvas) -> Unit): Boolean {
        var target = targets[drawable]
        if (target == null) {
            val callbackView = resolveCallbackView(drawable)
            if (callbackView != null && callbackView.javaClass.name == "com.oplus.systemui.volume.OplusVolumeSeekBar") {
                val settings = PanelSettings.read(callbackView.context)
                if (settings.enabled && settings.liquidGlassMaterial) {
                    attachSlider(callbackView, settings)
                    target = targets[drawable]
                }
            }
        }
        target ?: return false
        val host = target.host.get() ?: return false
        val bounds = drawable.bounds
        if (!canvas.isHardwareAccelerated || bounds.width() <= 1 || bounds.height() <= 1) {
            return false
        }
        if (target.manageConfig) {
            savedConfigs[target.config]?.let { saved ->
                if (applyLiquidConfig(saved)) {
                    runCatching { Reflect.call(target.proxy, "applyBlurConfig") }
                }
            }
        }
        clearProxyPlatformShader(target.proxy)
        val rawAmount = readBlurAmount(target.proxy)
        if (rawAmount <= 0.001f && target.role == LiquidGlassSurfaceRole.PANEL) return true
        val amount = if (rawAmount <= 0.001f) 1f else rawAmount
        val renderer = renderers.getOrPut(drawable) { Renderer() }
        val shader = renderer.obtainShader(target.style) ?: return false

        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val radius = resolveRadius(target, host, w, h)
        return runCatching {
            val density = host.resources.displayMetrics.density.coerceAtLeast(1f)
            val night = host.resources.configuration.isNightModeActive
            val node = renderer.node
            node.setPosition(bounds.left, bounds.top, bounds.right, bounds.bottom)
            val rec = node.beginRecording(bounds.width(), bounds.height())
            val previousDrawing = drawing.get()
            drawing.set(true)
            try {
                if (bounds.left != 0 || bounds.top != 0) {
                    rec.translate(-bounds.left.toFloat(), -bounds.top.toFloat())
                }
                drawOriginal(rec)
            } finally {
                drawing.set(previousDrawing)
                node.endRecording()
            }
            val state = ShaderState(
                style = target.style,
                role = target.role,
                w = w,
                h = h,
                radius = radius,
                density = density,
                night = night,
                amount = amount,
                tone = target.tone,
                highlightEnabled = target.highlightEnabled,
                tintEnabled = target.tintEnabled,
                dispersion = target.dispersion,
                opacityScale = target.opacityScale,
            )
            if (renderer.lastState != state) {
                when (target.style) {
                    LiquidGlassStyle.IOS26 -> bindIos26Shader(
                        shader = shader,
                        w = w,
                        h = h,
                        radius = radius,
                        density = density,
                        night = night,
                        amount = amount,
                        target = target,
                    )
                    LiquidGlassStyle.IOS27 -> bindIos27Shader(
                        shader = shader,
                        w = w,
                        h = h,
                        radius = radius,
                        density = density,
                        night = night,
                        amount = amount,
                        target = target,
                    )
                }
                node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"))
                renderer.lastState = state
            }
            canvas.drawRenderNode(node)
            true
        }.onFailure { error ->
            renderer.markFailed(target.style)
            ModuleDebugLog.e("GlassSoundbar", "LiquidGlass shader draw failed role=${target.role} style=${target.style}; falling back", error)
        }.getOrDefault(false)
    }

    private fun bindIos26Shader(
        shader: RuntimeShader,
        w: Float,
        h: Float,
        radius: Float,
        density: Float,
        night: Boolean,
        amount: Float,
        target: SurfaceTarget,
    ) {
        val spec = LiquidGlassParams.profile(target.role, LiquidGlassStyle.IOS26)
        val tint = LiquidGlassParams.tintRgba(night, target.tone, target.role, LiquidGlassStyle.IOS26, target.tintEnabled, target.opacityScale)
        shader.setFloatUniform("uSize", w, h)
        shader.setFloatUniform("uRadius", radius.coerceAtLeast(0f))
        shader.setFloatUniform(
            "uRefractionHeight",
            LiquidGlassParams.refractionHeightPx(w, h, density, target.role, LiquidGlassStyle.IOS26),
        )
        shader.setFloatUniform(
            "uRefractionAmount",
            LiquidGlassParams.refractionAmountPx(amount, density, target.role, LiquidGlassStyle.IOS26),
        )
        shader.setFloatUniform("uDepthEffect", spec.depthEffect)
        shader.setFloatUniform("uChromaticAberration", LiquidGlassParams.chromaticAberration(target.role, target.dispersion) * amount)
        shader.setFloatUniform("uTint", tint[0], tint[1], tint[2], tint[3])
        shader.setFloatUniform("uHighlight", if (target.highlightEnabled) 1f else 0f)
        shader.setFloatUniform("uAmount", amount)
        shader.setFloatUniform("uDark", if (night) 1f else 0f)
        shader.setFloatUniform("uPixelScale", density)
        shader.setFloatUniform("uSaturation", if (night) spec.saturationDark else spec.saturationLight)
        shader.setFloatUniform("uRimWidth", spec.rimWidthDp)
        shader.setFloatUniform("uRimStrength", if (night) spec.rimDark else spec.rimLight)
        shader.setFloatUniform("uRimExponent", spec.rimExponent)
        shader.setFloatUniform("uHairline", if (night) spec.hairlineDark else spec.hairlineLight)
        shader.setFloatUniform("uBevelStrength", if (night) spec.bevelDark else spec.bevelLight)
    }

    private fun bindIos27Shader(
        shader: RuntimeShader,
        w: Float,
        h: Float,
        radius: Float,
        density: Float,
        night: Boolean,
        amount: Float,
        target: SurfaceTarget,
    ) {
        val spec = LiquidGlassParams.ios27Spec(target.role, night, target.tone, target.tintEnabled, target.opacityScale)
        val turns = LiquidGlassParams.menuRimTurns(w, h, radius)
        val shine = spec.menuRimShine
        shader.setFloatUniform("uSize", w, h)
        shader.setFloatUniform("uRadius", radius.coerceAtLeast(0f))
        shader.setFloatUniform("uDensity", density)
        shader.setFloatUniform("uRefractionPx", spec.refractionDp * density)
        shader.setFloatUniform("uBevelPx", spec.bevelDp * density)
        shader.setFloatUniform("uSaturation", spec.saturation)
        shader.setFloatUniform("uBrightness", spec.brightness)
        shader.setFloatUniform("uTint", spec.tintR, spec.tintG, spec.tintB, spec.tintAlpha)
        shader.setFloatUniform("uContrast", spec.contrast)
        shader.setFloatUniform("uRim", spec.rim, spec.rimWidthDp, spec.rimTail, spec.rimFocus)
        shader.setFloatUniform("uRimAdded", spec.rimAdded)
        shader.setFloatUniform("uHairline", spec.hairline, spec.hairlineSide)
        shader.setFloatUniform("uMenuRim", spec.menuRimSide, spec.menuRimCorner, spec.menuRimFlat, spec.menuRimShine)
        shader.setFloatUniform("uShineTurns0", turns[0], turns[1], turns[2], turns[3])
        shader.setFloatUniform("uShineTurns1", turns[4], turns[5], turns[6], turns[7])
        shader.setFloatUniform("uShineLit0", shine, shine * 0.68f, shine * 0.48f, shine * 0.38f)
        shader.setFloatUniform("uShineLit1", shine * 0.17f, shine * 0.07f, shine * 0.03f, 0f)
        shader.setFloatUniform("uHighlight", if (target.highlightEnabled) 1f else 0f)
        shader.setFloatUniform("uAmount", amount)
        shader.setFloatUniform("uDispersion", LiquidGlassParams.chromaticAberration(target.role, target.dispersion))
    }

    fun detachView(view: View) {
        val toRemove = targets.entries.filter { it.value.host.get() === view }.map { it.key }
        toRemove.forEach(::detachDrawable)
    }

    fun detachDrawable(drawable: Drawable) {
        renderers.remove(drawable)?.node?.discardDisplayList()
        val removed = targets.remove(drawable) ?: return
        if (removed.manageConfig) {
            val stillInUse = targets.values.any { it.manageConfig && it.config === removed.config }
            if (!stillInUse) {
                savedConfigs.remove(removed.config)?.let(::restoreSavedConfig)
            }
        }
    }

    fun discardDisplayLists() {
        renderers.values.forEach {
            it.lastState = null
            it.node.discardDisplayList()
        }
    }

    fun restoreAll() {
        renderers.values.forEach { it.node.discardDisplayList() }
        renderers.clear()
        targets.clear()
        val saved = savedConfigs.values.toList()
        savedConfigs.clear()
        saved.forEach(::restoreSavedConfig)
    }

    fun beforePlatformDraw(actual: Any): Boolean {
        if (drawing.get() != true) return false
        clearPlatformShader(actual)
        return true
    }

    internal fun clearProxyPlatformShader(proxy: Any) {
        if (DeviceProfile.current != DeviceProfile.ONEPLUS_15) return
        runCatching { Reflect.call(proxy, "getCachePlatformStaticBlurDrawable") }
            .getOrNull()
            ?.let(::clearPlatformShader)
    }

    /**
     * PlatformBlurDrawable.applyBlurConfig skips resetting BlurDrawable.enableShader
     * when switched to BlurMixConfig.None, leaving prior slider/progress dark mix
     * shaders active on DrawableShader. Clear both blend params and shader flag.
     */
    internal fun clearPlatformShader(actual: Any): Boolean = runCatching {
        val renderer = Reflect.call(actual, "getBlurDrawable") ?: return@runCatching false
        if (Reflect.call(renderer, "getEnableShader") != true) return@runCatching false
        runCatching { Reflect.call(renderer, "setShaderBlendParams", ArrayList<Any>()) }
        Reflect.call(renderer, "setEnableBlurShader", false)
        true
    }.onFailure { error ->
        ModuleDebugLog.w("GlassSoundbar", "Failed to clear platform shader blend", error)
    }.getOrDefault(false)

    internal fun clearProxyBlendParamsOnly(proxy: Any) {
        if (DeviceProfile.current != DeviceProfile.ONEPLUS_15) return
        runCatching { Reflect.call(proxy, "getCachePlatformStaticBlurDrawable") }
            .getOrNull()
            ?.let(::clearPlatformBlendParamsOnly)
    }

    /** Clears only the shader tint array while preserving enableBlurShader so native edge light stays active. */
    internal fun clearPlatformBlendParamsOnly(actual: Any): Boolean = runCatching {
        val renderer = Reflect.call(actual, "getBlurDrawable") ?: return@runCatching false
        if (Reflect.call(renderer, "getEnableShader") != true) return@runCatching false
        Reflect.call(renderer, "setShaderBlendParams", ArrayList<Any>())
        true
    }.onFailure { error ->
        ModuleDebugLog.w("GlassSoundbar", "Failed to clear platform blend params", error)
    }.getOrDefault(false)

    private fun resolveRadius(target: SurfaceTarget, host: View, width: Float, height: Float): Float {
        target.fixedRadius?.let { return it }
        val capsule = min(width, height) * 0.5f
        val dynamic = when (target.role) {
            LiquidGlassSurfaceRole.SLIDER_TRACK ->
                runCatching { Reflect.call(host, "getCurBackgroundRadius") as? Float }.getOrNull()
            LiquidGlassSurfaceRole.SLIDER_PROGRESS ->
                runCatching { Reflect.field(host, "mCurProgressRadius") as? Float }.getOrNull()
            LiquidGlassSurfaceRole.BUTTON ->
                runCatching { Reflect.call(target.config, "getCornerRadius") as? Float }.getOrNull()
            LiquidGlassSurfaceRole.PANEL -> capsule
        }
        return dynamic?.takeIf { it > 0f } ?: capsule
    }

    private fun applyLiquidConfig(saved: SavedConfig): Boolean {
        var changed = saved.activePreset.applyTo(saved.config)
        if (saved.hasPlatformLight) {
            if (runCatching { Reflect.call(saved.config, "getGradientStrokeLineParam") }.getOrNull() != null) {
                runCatching { Reflect.call(saved.config, "setGradientStrokeLineParam", null) }
                changed = true
            }
            if (runCatching { Reflect.call(saved.config, "getOpticsParams") }.getOrNull() != null) {
                runCatching { Reflect.call(saved.config, "setOpticsParams", null) }
                changed = true
            }
            if (runCatching { Reflect.call(saved.config, "getInnerShadowParams") }.getOrNull() != null) {
                runCatching { Reflect.call(saved.config, "setInnerShadowParams", null) }
                changed = true
            }
        }
        return changed
    }

    private fun restoreSavedConfig(saved: SavedConfig) {
        runCatching {
            saved.original.applyTo(saved.config)
            if (saved.hasPlatformLight) {
                Reflect.call(saved.config, "setGradientStrokeLineParam", saved.stroke)
                Reflect.call(saved.config, "setOpticsParams", saved.optics)
                Reflect.call(saved.config, "setInnerShadowParams", saved.innerShadow)
            }
            Reflect.call(saved.proxy, "applyBlurConfig")
        }.onFailure { ModuleDebugLog.w("GlassSoundbar", "LiquidGlass config restore failed", it) }
    }

    private fun findAutoBlurDrawable(view: View): Drawable? {
        val bg = view.background ?: return null
        if (bg.javaClass.simpleName == "AutoBlurDrawable") return bg
        return runCatching {
            val type = Class.forName(
                "com.oplus.systemui.volume.utils.material.OplusVolumeBlurDrawableFinder",
                false,
                view.javaClass.classLoader,
            )
            val finder = type.getField("INSTANCE").get(null)!!
            Reflect.call(finder, "findAutoBlurDrawable", bg) as? Drawable
        }.getOrNull()
    }

    private fun clearMixConfig(loader: ClassLoader?): Any? = runCatching {
        Class.forName("com.oplusos.systemui.common.blurability.BlurMixConfig\$None", false, loader)
            .getField("INSTANCE")
            .get(null)
    }.getOrNull()
}
