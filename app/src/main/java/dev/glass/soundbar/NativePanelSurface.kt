package dev.glass.soundbar

/** Apply a shared collapsed-slider baseline, restoring this surface's own native state on exit. */
internal class NativePanelSurface(private val config: Any) {
    private val original = NativeSurfacePreset.capture(config)
    private var preset = original

    fun setPreset(
        baseline: NativeSurfacePreset,
        amount: Float,
        panel: Boolean,
        liquidGlass: Boolean = false,
        clearMix: Any? = null,
        glassStyle: LiquidGlassStyle = LiquidGlassStyle.IOS27,
        tintEnabled: Boolean = true,
        adjustSlider: Boolean = false,
        opacityScale: Float = 1f,
    ) {
        preset = when {
            panel && liquidGlass -> baseline.liquidGlass(clearMix, LiquidGlassParams.blurRadius(LiquidGlassSurfaceRole.PANEL, glassStyle))
            !tintEnabled || opacityScale <= 0.001f -> baseline.untinted(clearMix)
            panel -> baseline.toned(amount, panel = true, opacityScale = opacityScale)
            adjustSlider -> baseline.tonedSlider(amount, opacityScale = opacityScale)
            else -> baseline.toned(0f, panel = false)
        }
        apply()
    }

    fun apply(): Boolean = preset.applyTo(config)

    fun restore() {
        original.applyTo(config)
    }
}
