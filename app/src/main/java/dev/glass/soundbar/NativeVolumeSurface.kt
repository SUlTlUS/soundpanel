package dev.glass.soundbar

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import java.util.IdentityHashMap

/** Keep separate palettes for the panel, slider track, and filled progress layer. */
internal object NativeVolumeSurface {
    private data class Binding(val proxy: Any, val surface: NativePanelSurface)
    private var baseline: NativeSurfacePreset? = null
    private var progressBaseline: NativeSurfacePreset? = null
    private val buttonBaselines = IdentityHashMap<Any, NativeSurfacePreset>()
    private var panelTone = 0f
    private var panelTintEnabled = true
    private var panelOpacityScale = 1f
    private var sliderTone = 0f
    private var sliderTintEnabled = true
    private var sliderOpacityScale = 1f
    private val bindings = IdentityHashMap<Any, Binding>()
    private val backgrounds = IdentityHashMap<Drawable, Any>()
    private val untintedConfigs = IdentityHashMap<Any, Boolean>()
    private var panelTint: GradientDrawable? = null

    fun hasBaseline(): Boolean = baseline != null

    fun isUntintedDrawable(drawable: Drawable): Boolean =
        backgrounds[drawable]?.let { untintedConfigs[it] == true } == true

    fun panelTint(radius: Float): GradientDrawable? = if (!panelTintEnabled || panelOpacityScale <= 0.001f) null else {
        panelTint?.constantState?.newDrawable()?.mutate()?.let {
            (it as GradientDrawable).apply {
                setColor(NativeSurfacePreset.panelColor(panelTint!!.color!!.defaultColor, panelTone, panelOpacityScale))
                cornerRadius = radius
            }
        }
    }

    fun capture(
        slider: View,
        panelTone: Float,
        panelProxy: Any?,
        panelTintEnabled: Boolean = true,
        sliderTone: Float = 0f,
        sliderTintEnabled: Boolean = true,
        panelOpacityScale: Float = 1f,
        sliderOpacityScale: Float = 1f,
    ) {
        this.panelTone = panelTone
        this.panelTintEnabled = panelTintEnabled
        this.panelOpacityScale = panelOpacityScale
        this.sliderTone = sliderTone
        this.sliderTintEnabled = sliderTintEnabled
        this.sliderOpacityScale = sliderOpacityScale
        // Repeated expand requests must not capture our own toned material.
        if (baseline != null) return
        val proxy = blurProxy(slider)
        baseline = if (proxy != null) {
            val config = Reflect.call(proxy, "getBlurConfig")!!
            NativeLiquidGlass.originalPreset(config) ?: NativeSurfacePreset.capture(config)
        } else if (DeviceProfile.current == DeviceProfile.ACE_6 && panelProxy != null) {
            legacyBaseline(slider, panelProxy)
        } else null
        progressDrawable(slider)?.let { drawable ->
            val progressProxy = Reflect.call(drawable, "getViewBlurProxy")!!
            val config = Reflect.call(progressProxy, "getBlurConfig")!!
            progressBaseline = NativeLiquidGlass.originalPreset(config) ?: NativeSurfacePreset.capture(config)
            ModuleDebugLog.i(
                "GlassSoundbar",
                "Collapsed progress baseline: color=${Integer.toHexString(progressBaseline!!.color)} platform=${progressBaseline!!.platformMix}",
            )
        }
        baseline?.let {
            ModuleDebugLog.i(
                "GlassSoundbar",
                "Collapsed surface baseline: radius=${it.radius} color=${Integer.toHexString(it.color)} platform=${it.platformMix} motion=${it.motionMix} panelTone=$panelTone panelTint=$panelTintEnabled sliderTone=$sliderTone sliderTint=$sliderTintEnabled",
            )
        } ?: ModuleDebugLog.w("GlassSoundbar", "Collapsed surface has no supported blur material; retaining native surfaces")
    }

    fun bindPanel(
        proxy: Any,
        liquidGlass: Boolean = false,
        glassStyle: LiquidGlassStyle = LiquidGlassStyle.IOS27,
        panelTone: Float = this.panelTone,
        panelTintEnabled: Boolean = this.panelTintEnabled,
        panelOpacityScale: Float = this.panelOpacityScale,
    ): Boolean = baseline?.let {
        this.panelTone = panelTone
        this.panelTintEnabled = panelTintEnabled
        this.panelOpacityScale = panelOpacityScale
        val untinted = !panelTintEnabled || panelOpacityScale <= 0.001f
        val clearMix = if (liquidGlass || untinted) clearMixConfig(proxy.javaClass.classLoader) else null
        bind(
            proxy = proxy,
            preset = it,
            panel = true,
            role = "panel",
            liquidGlass = liquidGlass,
            clearMix = clearMix,
            glassStyle = glassStyle,
            toneAmount = panelTone,
            tintEnabled = panelTintEnabled,
            adjustSlider = false,
            opacityScale = panelOpacityScale,
        )
    } ?: false

    fun bindSlider(slider: View, liquidGlass: Boolean = false, settings: PanelSettings? = null) {
        if (liquidGlass && settings != null) {
            NativeLiquidGlass.attachSlider(slider, settings)
            return
        }
        val preset = baseline ?: return
        val sTone = settings?.sliderToneFor(slider.context) ?: sliderTone
        val sTintEnabled = settings?.sliderTintEnabled() ?: sliderTintEnabled
        val sOpacity = settings?.sliderTintAlphaScale() ?: sliderOpacityScale
        sliderTone = sTone
        sliderTintEnabled = sTintEnabled
        sliderOpacityScale = sOpacity
        val untinted = !sTintEnabled || sOpacity <= 0.001f
        val clearMix = if (untinted) clearMixConfig(slider.javaClass.classLoader) else null
        autoBlur(slider)?.let { drawable ->
            bindDrawable(
                drawable = drawable,
                preset = preset,
                role = "slider",
                toneAmount = sTone,
                tintEnabled = sTintEnabled,
                clearMix = clearMix,
                adjustSlider = true,
                opacityScale = sOpacity,
            )
        }
        progressBaseline?.let { progress ->
            progressDrawable(slider)?.let { drawable ->
                bindDrawable(
                    drawable = drawable,
                    preset = progress,
                    role = "progress",
                    toneAmount = 0f,
                    tintEnabled = true,
                    clearMix = null,
                    adjustSlider = false,
                )
            }
        }
    }

    fun bindButton(button: View, settings: PanelSettings) {
        if (settings.liquidGlassMaterial) {
            NativeLiquidGlass.attachButton(button, settings)
            return
        }
        val drawable = autoBlur(button) ?: return
        val proxy = Reflect.call(drawable, "getViewBlurProxy") ?: return
        val config = Reflect.call(proxy, "getBlurConfig") ?: return
        val preset = buttonBaselines.getOrPut(config) {
            NativeLiquidGlass.originalPreset(config) ?: NativeSurfacePreset.capture(config)
        }
        val sTone = settings.sliderToneFor(button.context)
        val sTintEnabled = settings.sliderTintEnabled()
        val sOpacity = settings.sliderTintAlphaScale()
        sliderTone = sTone
        sliderTintEnabled = sTintEnabled
        sliderOpacityScale = sOpacity
        val untinted = !sTintEnabled || sOpacity <= 0.001f
        val clearMix = if (untinted) clearMixConfig(button.javaClass.classLoader) else null
        bindDrawable(
            drawable = drawable,
            preset = preset,
            role = "button",
            toneAmount = sTone,
            tintEnabled = sTintEnabled,
            clearMix = clearMix,
            adjustSlider = true,
            opacityScale = sOpacity,
        )
    }

    fun syncCollapsedSliders(native: Any, settings: PanelSettings) {
        if (!settings.enabled || settings.liquidGlassMaterial) {
            if (!settings.enabled) restore()
            return
        }
        val root = Reflect.fieldOrNull(native, "mDialogView") as? View ?: return
        val sTone = settings.sliderToneFor(root.context)
        val sTint = settings.sliderTintEnabled()
        val sOpacity = settings.sliderTintAlphaScale()
        if (sTint && kotlin.math.abs(sTone) <= 0.001f && kotlin.math.abs(sOpacity - 1f) <= 0.001f) {
            if (NativePanelLayout.activeRoot == null) restore()
            return
        }
        runCatching {
            val interactor = Reflect.fieldOrNull(native, "volumeInteractor")
            val adapter = Reflect.fieldOrNull(native, "volumeListAdapter")
            val rows = (listOfNotNull(interactor?.let { Reflect.call(it, "getActiveRow") }) +
                ((adapter?.let { Reflect.call(it, "getSideShowList") } as? List<*>) ?: emptyList<Any?>()))
                .filterNotNull()
                .distinct()
            val sliders = rows.mapNotNull { Reflect.call(it, "getSlider") as? View }
            val first = sliders.firstOrNull { it.background != null }
            if (first != null) {
                if (!hasBaseline()) {
                    capture(
                        slider = first,
                        panelTone = settings.panelToneFor(root.context),
                        panelProxy = null,
                        panelTintEnabled = settings.panelTintEnabled(),
                        sliderTone = sTone,
                        sliderTintEnabled = sTint,
                        panelOpacityScale = settings.panelTintAlphaScale(),
                        sliderOpacityScale = sOpacity,
                    )
                } else {
                    sliderTone = sTone
                    sliderTintEnabled = sTint
                    sliderOpacityScale = sOpacity
                }
                sliders.forEach { bindSlider(it, liquidGlass = false, settings = settings) }
            }
            val buttons = buildList {
                (Reflect.fieldOrNull(native, "mMoreRowStreamLl") as? View)?.let(::add)
                (Reflect.fieldOrNull(native, "mAppVolumeAdjustFl") as? View)?.let(::add)
                addAll(NativeActions.actionFrames(native))
            }.distinct()
            buttons.forEach { bindButton(it, settings) }
        }.onFailure { ModuleDebugLog.w("GlassSoundbar", "Collapsed native slider surface sync failed", it) }
    }

    private fun bindDrawable(
        drawable: Drawable,
        preset: NativeSurfacePreset,
        role: String,
        toneAmount: Float,
        tintEnabled: Boolean,
        clearMix: Any?,
        adjustSlider: Boolean,
        opacityScale: Float = 1f,
    ) {
        val proxy = Reflect.call(drawable, "getViewBlurProxy") ?: return
        val config = Reflect.call(proxy, "getBlurConfig") ?: return
        backgrounds[drawable] = config
        bind(
            proxy = proxy,
            preset = preset,
            panel = false,
            role = role,
            liquidGlass = false,
            clearMix = clearMix,
            glassStyle = LiquidGlassStyle.IOS27,
            toneAmount = toneAmount,
            tintEnabled = tintEnabled,
            adjustSlider = adjustSlider,
            opacityScale = opacityScale,
        )
    }

    private fun bind(
        proxy: Any,
        preset: NativeSurfacePreset,
        panel: Boolean,
        role: String,
        liquidGlass: Boolean = false,
        clearMix: Any? = null,
        glassStyle: LiquidGlassStyle = LiquidGlassStyle.IOS27,
        toneAmount: Float = panelTone,
        tintEnabled: Boolean = true,
        adjustSlider: Boolean = false,
        opacityScale: Float = 1f,
    ): Boolean {
        val config = Reflect.call(proxy, "getBlurConfig") ?: return false
        val surface = bindings.getOrPut(config) {
            NativePanelTone.restore(config)
            Binding(proxy, NativePanelSurface(config))
        }.surface
        surface.setPreset(
            baseline = preset,
            amount = toneAmount,
            panel = panel,
            liquidGlass = liquidGlass,
            clearMix = clearMix,
            glassStyle = glassStyle,
            tintEnabled = tintEnabled,
            adjustSlider = adjustSlider,
            opacityScale = opacityScale,
        )
        val untinted = !liquidGlass && (!tintEnabled || opacityScale <= 0.001f)
        untintedConfigs[config] = untinted
        if (untinted) {
            NativeLiquidGlass.clearProxyBlendParamsOnly(proxy)
        }
        ModuleDebugLog.i(
            "GlassSoundbar",
            "Surface bound: role=$role liquidGlass=$liquidGlass tintEnabled=$tintEnabled config=${System.identityHashCode(config)} mix=${System.identityHashCode(Reflect.call(config, "getPlatformMixConfig"))} tone=$toneAmount color=${Integer.toHexString(Reflect.call(config, "getBlurColor") as Int)}",
        )
        Reflect.call(proxy, "applyBlurConfig")
        return true
    }

    private fun clearMixConfig(loader: ClassLoader?): Any? = runCatching {
        Class.forName("com.oplusos.systemui.common.blurability.BlurMixConfig\$None", false, loader)
            .getField("INSTANCE")
            .get(null)
    }.getOrNull()

    fun restoreAfterNativeRefresh(config: Any): Boolean {
        val binding = bindings[config] ?: return false
        binding.surface.apply()
        if (untintedConfigs[config] == true) {
            NativeLiquidGlass.clearProxyBlendParamsOnly(binding.proxy)
        }
        return true
    }

    fun beforeDraw(drawable: Drawable) {
        val config = backgrounds[drawable] ?: return
        val binding = bindings[config] ?: return
        // Reuse prepared mixes instead of cloning shader layers on every animation frame.
        if (binding.surface.apply()) Reflect.call(binding.proxy, "applyBlurConfig")
        if (untintedConfigs[config] == true) {
            NativeLiquidGlass.clearProxyBlendParamsOnly(binding.proxy)
        }
    }

    fun restore() {
        backgrounds.clear()
        untintedConfigs.clear()
        val saved = bindings.values.toList()
        bindings.clear()
        baseline = null
        progressBaseline = null
        buttonBaselines.clear()
        panelTint = null
        saved.forEach {
            it.surface.restore()
            Reflect.call(it.proxy, "applyBlurConfig")
        }
    }

    private fun finder(slider: View): Any {
        val type = Class.forName("com.oplus.systemui.volume.utils.material.OplusVolumeBlurDrawableFinder", false, slider.javaClass.classLoader)
        return type.getField("INSTANCE").get(null)!!
    }

    private fun autoBlur(slider: View): Drawable? =
        Reflect.call(finder(slider), "findAutoBlurDrawable", slider.background) as? Drawable

    private fun blurProxy(slider: View): Any? = autoBlur(slider)?.let { Reflect.call(it, "getViewBlurProxy") }

    private fun progressDrawable(slider: View): Drawable? =
        if (DeviceProfile.current == DeviceProfile.ONEPLUS_15) Reflect.field(slider, "mProgressBlurDrawable") as? Drawable
        else null

    private fun legacyTint(slider: View): GradientDrawable? {
        val wrapped = slider.background ?: return null
        val content = if (wrapped.javaClass.methods.any { it.name == "getContent" && it.parameterCount == 0 }) {
            Reflect.call(wrapped, "getContent") as? Drawable
        } else wrapped
        val layer = content as? LayerDrawable ?: return null
        if (layer.numberOfLayers < 2) return null
        if (Reflect.call(finder(slider), "findBackgroundBlurDrawable", wrapped) == null) return null
        return (layer.getDrawable(1) as? GradientDrawable)?.takeIf { it.color != null }
    }

    private fun legacyBaseline(slider: View, panelProxy: Any): NativeSurfacePreset? {
        val tint = legacyTint(slider) ?: return null
        panelTint = tint.constantState?.newDrawable()?.mutate() as? GradientDrawable
        val loader = slider.javaClass.classLoader
        val managerType = Class.forName("com.oplus.systemui.volume.utils.material.VolumeBlurManager", false, loader)
        val manager = managerType.getField("INSTANCE").get(null)!!
        val radius = Reflect.call(manager, "getVolumeBarBlurStrengthMaxPx", slider.context) as Int
        val colorType = Class.forName("com.oplusos.systemui.common.blurability.MixColor", false, loader)
        // Exact Ace 6 getVolumeBarBackground arrays: bottom 0, top RGBA 0.6.
        val color = colorType.getConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType).newInstance(0, 0x99999999.toInt(), 0)
        val mixType = Class.forName("com.oplusos.systemui.common.blurability.BlurMixConfig\$BlurMixSingle", false, loader)
        val mix = mixType.getConstructor(colorType).newInstance(color)
        val panel = NativeSurfacePreset.capture(Reflect.call(panelProxy, "getBlurConfig")!!)
        return panel.copy(
            radius = radius, motionRadius = panel.motionRadius?.let { radius }, color = 0, motionMix = mix,
        )
    }
}
