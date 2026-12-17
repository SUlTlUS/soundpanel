package dev.glass.soundbar

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min

internal enum class LiquidGlassSurfaceRole {
    PANEL,
    SLIDER_TRACK,
    SLIDER_PROGRESS,
    BUTTON,
}

internal data class LiquidGlassProfile(
    val blurRadius: Int,
    val refractionHeightDp: Float,
    val refractionHeightRatio: Float,
    val refractionAmountDp: Float,
    val depthEffect: Float,
    val chromaticAberration: Float,
    val saturationLight: Float,
    val saturationDark: Float,
    val rimWidthDp: Float,
    val rimLight: Float,
    val rimDark: Float,
    val rimExponent: Float,
    val hairlineLight: Float,
    val hairlineDark: Float,
    val bevelLight: Float,
    val bevelDark: Float,
)

internal data class Ios27GlassSpec(
    val blurRadius: Int,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val tintAlpha: Float,
    val contrast: Float,
    val refractionDp: Float,
    val bevelDp: Float,
    val saturation: Float,
    val brightness: Float,
    val rim: Float,
    val rimWidthDp: Float,
    val rimTail: Float,
    val rimFocus: Float,
    val rimAdded: Float,
    val menuRimSide: Float,
    val menuRimCorner: Float,
    val menuRimFlat: Float,
    val menuRimShine: Float,
    val hairline: Float,
    val hairlineSide: Float,
    val dispersion: Float = 0f,
)

/** Pure parameters and iOS 26 / iOS 27 optical profiles for SystemUI Liquid Glass surfaces. */
internal object LiquidGlassParams {
    const val BLUR_RADIUS = 38

    private val ios26Panel = LiquidGlassProfile(
        blurRadius = 28,
        refractionHeightDp = 26f,
        refractionHeightRatio = 0.30f,
        refractionAmountDp = -30f,
        depthEffect = 0.28f,
        chromaticAberration = 0.25f,
        saturationLight = 1.28f,
        saturationDark = 1.34f,
        rimWidthDp = 1.35f,
        rimLight = 0.72f,
        rimDark = 0.54f,
        rimExponent = 2.4f,
        hairlineLight = 0f,
        hairlineDark = 0f,
        bevelLight = 0.11f,
        bevelDark = 0.07f,
    )

    private val ios26SliderTrack = LiquidGlassProfile(
        blurRadius = 24,
        refractionHeightDp = 14f,
        refractionHeightRatio = 0.34f,
        refractionAmountDp = -18f,
        depthEffect = 0.22f,
        chromaticAberration = 0.22f,
        saturationLight = 1.24f,
        saturationDark = 1.30f,
        rimWidthDp = 1.25f,
        rimLight = 0.64f,
        rimDark = 0.46f,
        rimExponent = 2.3f,
        hairlineLight = 0f,
        hairlineDark = 0f,
        bevelLight = 0.09f,
        bevelDark = 0.06f,
    )

    private val ios26SliderProgress = LiquidGlassProfile(
        blurRadius = 16,
        refractionHeightDp = 10f,
        refractionHeightRatio = 0.28f,
        refractionAmountDp = -12f,
        depthEffect = 0.15f,
        chromaticAberration = 0.12f,
        saturationLight = 1.12f,
        saturationDark = 1.16f,
        rimWidthDp = 1.15f,
        rimLight = 0.55f,
        rimDark = 0.42f,
        rimExponent = 2.2f,
        hairlineLight = 0.08f,
        hairlineDark = 0.06f,
        bevelLight = 0.08f,
        bevelDark = 0.05f,
    )

    private val ios26Button = LiquidGlassProfile(
        blurRadius = 20,
        refractionHeightDp = 14f,
        refractionHeightRatio = 0.36f,
        refractionAmountDp = -19f,
        depthEffect = 0.26f,
        chromaticAberration = 0.25f,
        saturationLight = 1.28f,
        saturationDark = 1.34f,
        rimWidthDp = 1.30f,
        rimLight = 0.74f,
        rimDark = 0.54f,
        rimExponent = 2.4f,
        hairlineLight = 0f,
        hairlineDark = 0f,
        bevelLight = 0.11f,
        bevelDark = 0.07f,
    )

    fun profile(role: LiquidGlassSurfaceRole, style: LiquidGlassStyle): LiquidGlassProfile = when (role) {
        LiquidGlassSurfaceRole.PANEL -> ios26Panel
        LiquidGlassSurfaceRole.SLIDER_TRACK -> ios26SliderTrack
        LiquidGlassSurfaceRole.SLIDER_PROGRESS -> ios26SliderProgress
        LiquidGlassSurfaceRole.BUTTON -> ios26Button
    }

    /** Exact upstream GlassStyle presets (alert / regular / pill) mapped to each SystemUI role. */
    fun ios27Spec(
        role: LiquidGlassSurfaceRole,
        night: Boolean,
        tone: Float = 0f,
        tintEnabled: Boolean = true,
        opacityScale: Float = 1f,
    ): Ios27GlassSpec {
        val base = when (role) {
            LiquidGlassSurfaceRole.PANEL -> if (night) {
                Ios27GlassSpec(
                    blurRadius = 28,
                    tintR = 0.09f, tintG = 0.10f, tintB = 0.12f, tintAlpha = 0.28f,
                    contrast = -0.18f,
                    refractionDp = 60f, bevelDp = 20f,
                    saturation = 1.45f, brightness = 1.0f,
                    rim = 0f, rimWidthDp = 1.3f, rimTail = 0f, rimFocus = 0f, rimAdded = 0f,
                    menuRimSide = 0.75f, menuRimCorner = 0.10f, menuRimFlat = 0.03f, menuRimShine = 0.22f,
                    hairline = 0f, hairlineSide = 0f,
                )
            } else {
                Ios27GlassSpec(
                    blurRadius = 28,
                    tintR = 0.99f, tintG = 0.99f, tintB = 1.0f, tintAlpha = 0.22f,
                    contrast = 0.14f,
                    refractionDp = 60f, bevelDp = 20f,
                    saturation = 1.45f, brightness = 1.03f,
                    rim = 0f, rimWidthDp = 1.3f, rimTail = 0f, rimFocus = 0f, rimAdded = 0f,
                    menuRimSide = 0.35f, menuRimCorner = 0.22f, menuRimFlat = 0.12f, menuRimShine = 0.16f,
                    hairline = 0f, hairlineSide = 0f,
                )
            }
            LiquidGlassSurfaceRole.BUTTON -> if (night) {
                Ios27GlassSpec(
                    blurRadius = 10,
                    tintR = 0.271f, tintG = 0.271f, tintB = 0.294f, tintAlpha = 0.62f,
                    contrast = -0.4f,
                    refractionDp = 60f, bevelDp = 20f,
                    saturation = 2.84f, brightness = 1.0f,
                    rim = 0.28f, rimWidthDp = 1.2f, rimTail = 0.17f, rimFocus = 1.0f, rimAdded = 0.38f,
                    menuRimSide = 0f, menuRimCorner = 0f, menuRimFlat = 0f, menuRimShine = 0f,
                    hairline = 0f, hairlineSide = 0.75f,
                )
            } else {
                Ios27GlassSpec(
                    blurRadius = 10,
                    tintR = 0.992f, tintG = 0.992f, tintB = 0.992f, tintAlpha = 0.54f,
                    contrast = 0.4f,
                    refractionDp = 60f, bevelDp = 20f,
                    saturation = 2.08f, brightness = 1.0f,
                    rim = 0.28f, rimWidthDp = 1.2f, rimTail = 0.17f, rimFocus = 1.0f, rimAdded = 0.38f,
                    menuRimSide = 0f, menuRimCorner = 0f, menuRimFlat = 0f, menuRimShine = 0f,
                    hairline = 0.25f, hairlineSide = 0.75f,
                )
            }
            LiquidGlassSurfaceRole.SLIDER_TRACK -> if (night) {
                Ios27GlassSpec(
                    blurRadius = 38,
                    tintR = 0.271f, tintG = 0.271f, tintB = 0.294f, tintAlpha = 0.48f,
                    contrast = -0.4f,
                    refractionDp = 60f, bevelDp = 20f,
                    saturation = 1.925f, brightness = 1.0f,
                    rim = 0.35f, rimWidthDp = 1.3f, rimTail = 0f, rimFocus = 0f, rimAdded = 0f,
                    menuRimSide = 0f, menuRimCorner = 0f, menuRimFlat = 0f, menuRimShine = 0f,
                    hairline = 0f, hairlineSide = 0.55f,
                )
            } else {
                Ios27GlassSpec(
                    blurRadius = 38,
                    tintR = 0.957f, tintG = 0.957f, tintB = 0.957f, tintAlpha = 0.576f,
                    contrast = 0.4f,
                    refractionDp = 60f, bevelDp = 20f,
                    saturation = 2.1f, brightness = 1.0f,
                    rim = 0.60f, rimWidthDp = 1.3f, rimTail = 0f, rimFocus = 0f, rimAdded = 0f,
                    menuRimSide = 0f, menuRimCorner = 0f, menuRimFlat = 0f, menuRimShine = 0f,
                    hairline = 0.35f, hairlineSide = 0.55f,
                )
            }
            LiquidGlassSurfaceRole.SLIDER_PROGRESS -> if (night) {
                Ios27GlassSpec(
                    blurRadius = 18,
                    tintR = 0.969f, tintG = 0.976f, tintB = 1.0f, tintAlpha = 0.84f,
                    contrast = 0f,
                    refractionDp = 24f, bevelDp = 10f,
                    saturation = 1.15f, brightness = 1.05f,
                    rim = 0.26f, rimWidthDp = 1.2f, rimTail = 0.10f, rimFocus = 0.5f, rimAdded = 0.30f,
                    menuRimSide = 0f, menuRimCorner = 0f, menuRimFlat = 0f, menuRimShine = 0f,
                    hairline = 0.12f, hairlineSide = 0.20f,
                )
            } else {
                Ios27GlassSpec(
                    blurRadius = 18,
                    tintR = 1.0f, tintG = 1.0f, tintB = 1.0f, tintAlpha = 0.86f,
                    contrast = 0f,
                    refractionDp = 24f, bevelDp = 10f,
                    saturation = 1.15f, brightness = 1.05f,
                    rim = 0.26f, rimWidthDp = 1.2f, rimTail = 0.10f, rimFocus = 0.5f, rimAdded = 0.30f,
                    menuRimSide = 0f, menuRimCorner = 0f, menuRimFlat = 0f, menuRimShine = 0f,
                    hairline = 0.12f, hairlineSide = 0.20f,
                )
            }
        }
        val scale = opacityScale.coerceIn(0f, 2f)
        if ((!tintEnabled || scale <= 0.001f) && role != LiquidGlassSurfaceRole.SLIDER_PROGRESS) {
            return base.copy(tintAlpha = 0f, contrast = 0f, brightness = 1.0f)
        }
        val t = tone.coerceIn(-1f, 1f)
        if (role == LiquidGlassSurfaceRole.SLIDER_PROGRESS) return base
        val toned = if (abs(t) <= 0.001f) {
            base
        } else if (role == LiquidGlassSurfaceRole.PANEL) {
            if (t > 0f) {
                if (night) {
                    base.copy(
                        tintR = lerp(base.tintR, 0.92f, t),
                        tintG = lerp(base.tintG, 0.94f, t),
                        tintB = lerp(base.tintB, 0.98f, t),
                        tintAlpha = (base.tintAlpha + 0.18f * t).coerceIn(0f, 0.85f),
                        contrast = base.contrast * (1f - t),
                    )
                } else {
                    base.copy(
                        tintR = 1.0f,
                        tintG = 1.0f,
                        tintB = 1.0f,
                        tintAlpha = (base.tintAlpha + 0.26f * t).coerceIn(0f, 0.85f),
                    )
                }
            } else {
                val k = -t
                if (night) {
                    base.copy(
                        tintR = lerp(base.tintR, 0.02f, k),
                        tintG = lerp(base.tintG, 0.02f, k),
                        tintB = lerp(base.tintB, 0.03f, k),
                        tintAlpha = (base.tintAlpha + 0.28f * k).coerceIn(0f, 0.85f),
                    )
                } else {
                    base.copy(
                        tintR = lerp(base.tintR, 0.08f, k),
                        tintG = lerp(base.tintG, 0.09f, k),
                        tintB = lerp(base.tintB, 0.12f, k),
                        tintAlpha = (base.tintAlpha + 0.26f * k).coerceIn(0f, 0.85f),
                        contrast = base.contrast * (1f - k),
                    )
                }
            }
        } else {
            val weight = if (role == LiquidGlassSurfaceRole.SLIDER_TRACK || role == LiquidGlassSurfaceRole.BUTTON) 0.45f else 1f
            val delta = t * weight
            if (delta > 0f) {
                base.copy(
                    tintR = lerp(base.tintR, 0.98f, delta * 0.85f),
                    tintG = lerp(base.tintG, 0.98f, delta * 0.85f),
                    tintB = lerp(base.tintB, 1.0f, delta * 0.85f),
                    tintAlpha = (base.tintAlpha + 0.14f * delta).coerceIn(0f, 0.95f),
                    contrast = if (base.contrast < 0f) base.contrast * (1f - delta) else base.contrast,
                )
            } else {
                val k = -delta
                base.copy(
                    tintR = lerp(base.tintR, 0.05f, k * 0.85f),
                    tintG = lerp(base.tintG, 0.05f, k * 0.85f),
                    tintB = lerp(base.tintB, 0.07f, k * 0.85f),
                    tintAlpha = (base.tintAlpha + 0.18f * k).coerceIn(0f, 0.95f),
                    contrast = if (base.contrast > 0f) base.contrast * (1f - k) else base.contrast,
                )
            }
        }
        if (abs(scale - 1f) <= 0.001f) return toned
        val maxAlpha = if (role == LiquidGlassSurfaceRole.PANEL) 0.85f else 0.95f
        return toned.copy(
            tintAlpha = (toned.tintAlpha * scale).coerceIn(0f, maxAlpha),
            contrast = if (scale < 1f) toned.contrast * scale else toned.contrast,
        )
    }

    fun chromaticAberration(role: LiquidGlassSurfaceRole, dispersion: Float = PanelSettings.DEFAULT_DISPERSION): Float {
        val amount = dispersion.coerceIn(0f, 1f)
        val scale = when (role) {
            LiquidGlassSurfaceRole.PANEL -> 1.0f
            LiquidGlassSurfaceRole.BUTTON -> 1.0f
            LiquidGlassSurfaceRole.SLIDER_TRACK -> 0.88f
            LiquidGlassSurfaceRole.SLIDER_PROGRESS -> 0.48f
        }
        return amount * scale
    }

    fun blurRadius(role: LiquidGlassSurfaceRole, style: LiquidGlassStyle): Int = when (style) {
        LiquidGlassStyle.IOS26 -> profile(role, style).blurRadius
        LiquidGlassStyle.IOS27 -> ios27Spec(role, night = false).blurRadius
    }

    /** Eight angular rim stops from top (0) to right side (PI/2), matching GlassRenderer.menuRimTurns. */
    fun menuRimTurns(width: Float, height: Float, radius: Float): FloatArray {
        val halfWidth = (width * 0.5f).coerceAtLeast(0.001f)
        val halfHeight = (height * 0.5f).coerceAtLeast(0.001f)
        val round = radius.coerceIn(0f, min(halfWidth, halfHeight))
        val along = floatArrayOf(1.53f, 1f, 0.3f, 0f, 0f, 0f)
        val down = floatArrayOf(0f, 0f, 0.3f, 1f, 1.5f, 2f)
        val stops = FloatArray(8)
        stops[0] = 0f
        for (i in 0 until 6) {
            val x = (halfWidth - min(along[i] * round, halfWidth)).coerceAtLeast(0f)
            val y = (halfHeight - min(down[i] * round, halfHeight)).coerceAtLeast(0f)
            stops[i + 1] = maxOf(stops[i], atan2(x, y))
        }
        stops[7] = (PI * 0.5).toFloat()
        return stops
    }

    fun refractionHeightPx(
        width: Float,
        height: Float,
        density: Float,
        role: LiquidGlassSurfaceRole = LiquidGlassSurfaceRole.PANEL,
        style: LiquidGlassStyle = LiquidGlassStyle.IOS27,
    ): Float {
        if (style == LiquidGlassStyle.IOS27) {
            val scale = density.coerceAtLeast(1f)
            val halfMinor = min(width, height).coerceAtLeast(1f) * 0.5f
            return min(ios27Spec(role, night = false).bevelDp * scale, halfMinor * 0.5f).coerceAtLeast(1f)
        }
        val spec = profile(role, style)
        val scale = density.coerceAtLeast(1f)
        val dim = min(width, height).coerceAtLeast(1f)
        return min(spec.refractionHeightDp * scale, dim * spec.refractionHeightRatio).coerceAtLeast(1f)
    }

    fun refractionAmountPx(
        amount: Float,
        density: Float,
        role: LiquidGlassSurfaceRole = LiquidGlassSurfaceRole.PANEL,
        style: LiquidGlassStyle = LiquidGlassStyle.IOS27,
    ): Float = when (style) {
        LiquidGlassStyle.IOS26 -> profile(role, style).refractionAmountDp * density.coerceAtLeast(1f) * amount.coerceIn(0f, 1f)
        LiquidGlassStyle.IOS27 -> ios27Spec(role, night = false).refractionDp * density.coerceAtLeast(1f) * amount.coerceIn(0f, 1f)
    }

    fun tintRgba(
        night: Boolean,
        tone: Float,
        role: LiquidGlassSurfaceRole = LiquidGlassSurfaceRole.PANEL,
        style: LiquidGlassStyle = LiquidGlassStyle.IOS27,
        tintEnabled: Boolean = true,
        opacityScale: Float = 1f,
    ): FloatArray {
        val scale = opacityScale.coerceIn(0f, 2f)
        if ((!tintEnabled || scale <= 0.001f) && role != LiquidGlassSurfaceRole.SLIDER_PROGRESS) {
            return floatArrayOf(0f, 0f, 0f, 0f)
        }
        if (style == LiquidGlassStyle.IOS27) {
            val spec = ios27Spec(role, night, tone, tintEnabled, scale)
            return floatArrayOf(spec.tintR, spec.tintG, spec.tintB, spec.tintAlpha)
        }
        val t = tone.coerceIn(-1f, 1f)
        val rgba = when (role) {
            LiquidGlassSurfaceRole.PANEL -> ios26PanelTintRgba(night, t)
            LiquidGlassSurfaceRole.SLIDER_TRACK -> ios26SliderTrackTintRgba(night, t)
            LiquidGlassSurfaceRole.SLIDER_PROGRESS -> ios26SliderProgressTintRgba(night)
            LiquidGlassSurfaceRole.BUTTON -> ios26ButtonTintRgba(night, t)
        }
        if (role != LiquidGlassSurfaceRole.SLIDER_PROGRESS && abs(scale - 1f) > 0.001f) {
            rgba[3] = (rgba[3] * scale).coerceIn(0f, 0.95f)
        }
        return rgba
    }

    private fun ios26PanelTintRgba(night: Boolean, t: Float): FloatArray = if (night) {
        when {
            t > 0f -> floatArrayOf(lerp(0.08f, 0.88f, t), lerp(0.09f, 0.90f, t), lerp(0.11f, 0.94f, t), 0.24f + 0.10f * t)
            t < 0f -> floatArrayOf(lerp(0.08f, 0.02f, -t), lerp(0.09f, 0.02f, -t), lerp(0.11f, 0.03f, -t), 0.24f + 0.22f * (-t))
            else -> floatArrayOf(0.08f, 0.09f, 0.11f, 0.24f)
        }
    } else {
        val channel = if (t >= 0f) 1f else lerp(1f, 0.10f, -t)
        val blue = if (t < 0f) lerp(1f, 0.14f, -t) else 1f
        floatArrayOf(channel, channel, blue, 0.14f + abs(t) * 0.18f)
    }

    private fun ios26SliderTrackTintRgba(night: Boolean, t: Float): FloatArray = if (night) {
        floatArrayOf(
            lerp(0.10f, if (t > 0f) 0.48f else 0.03f, abs(t) * 0.5f),
            lerp(0.11f, if (t > 0f) 0.50f else 0.03f, abs(t) * 0.5f),
            lerp(0.14f, if (t > 0f) 0.54f else 0.05f, abs(t) * 0.5f),
            0.30f + abs(t) * 0.10f,
        )
    } else {
        val base = if (t >= 0f) lerp(0.84f, 0.96f, t * 0.5f) else lerp(0.84f, 0.28f, -t * 0.5f)
        floatArrayOf(base, base + 0.01f, (base + 0.04f).coerceAtMost(1f), 0.22f + abs(t) * 0.10f)
    }

    private fun ios26SliderProgressTintRgba(night: Boolean): FloatArray =
        if (night) floatArrayOf(0.96f, 0.97f, 1.0f, 0.76f)
        else floatArrayOf(1.0f, 1.0f, 1.0f, 0.78f)

    private fun ios26ButtonTintRgba(night: Boolean, t: Float): FloatArray = if (night) {
        when {
            t > 0f -> floatArrayOf(lerp(0.09f, 0.86f, t), lerp(0.10f, 0.88f, t), lerp(0.12f, 0.92f, t), 0.28f + 0.10f * t)
            t < 0f -> floatArrayOf(lerp(0.09f, 0.03f, -t), lerp(0.10f, 0.03f, -t), lerp(0.12f, 0.04f, -t), 0.28f + 0.18f * (-t))
            else -> floatArrayOf(0.09f, 0.10f, 0.12f, 0.28f)
        }
    } else {
        val channel = if (t >= 0f) 1f else lerp(1f, 0.14f, -t)
        val blue = if (t < 0f) lerp(1f, 0.18f, -t) else 1f
        floatArrayOf(channel, channel, blue, 0.18f + abs(t) * 0.16f)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

internal const val LiquidGlassIos26Shader = """
    uniform shader content;
    uniform float2 uSize;
    uniform float uRadius;
    uniform float uRefractionHeight;
    uniform float uRefractionAmount;
    uniform float uDepthEffect;
    uniform float uChromaticAberration;
    uniform float4 uTint;
    uniform float uHighlight;
    uniform float uAmount;
    uniform float uDark;
    uniform float uPixelScale;
    uniform float uSaturation;
    uniform float uRimWidth;
    uniform float uRimStrength;
    uniform float uRimExponent;
    uniform float uHairline;
    uniform float uBevelStrength;

    float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
        float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
        float outside = length(max(cornerCoord, 0.0));
        float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
        return outside + inside - radius;
    }

    float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
        float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
        if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
            return sign(coord) * normalize(max(cornerCoord, 0.001));
        } else {
            float gradX = step(cornerCoord.y, cornerCoord.x);
            return sign(coord) * float2(gradX, 1.0 - gradX);
        }
    }

    float circleMap(float x) {
        float c = clamp(x, 0.0, 1.0);
        return 1.0 - sqrt(max(0.0, 1.0 - c * c));
    }

    half4 sampleClamped(float2 p) {
        float2 lo = float2(min(1.5, uSize.x * 0.25), min(1.5, uSize.y * 0.25));
        float2 hi = max(uSize - lo, lo);
        return content.eval(clamp(p, lo, hi));
    }

    half4 main(float2 coord) {
        float2 halfSize = max(uSize * 0.5, float2(1.0));
        float2 centered = coord - halfSize;
        float radius = min(uRadius, min(halfSize.x, halfSize.y));
        float sd = sdRoundedRect(centered, halfSize, radius);
        if (sd > 1.0) {
            return half4(0.0);
        }
        float shape = smoothstep(0.6, -1.0, sd);

        half4 glass;
        if (-sd >= uRefractionHeight) {
            glass = sampleClamped(coord);
        } else {
            float clampedSd = min(sd, 0.0);
            float d = circleMap(1.0 - (-clampedSd) / max(uRefractionHeight, 1.0)) * uRefractionAmount;
            float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
            float2 cDir = length(centered) > 0.001 ? centered / length(centered) : float2(0.0);
            float2 gVec = gradSdRoundedRect(centered, halfSize, gradRadius) + uDepthEffect * cDir;
            float2 grad = length(gVec) > 0.001 ? gVec / length(gVec) : float2(0.0);

            float2 refractedCoord = coord + d * grad;
            if (uChromaticAberration <= 0.01) {
                glass = sampleClamped(refractedCoord);
            } else {
                float dispersionIntensity = uChromaticAberration * ((centered.x * centered.y) / max(halfSize.x * halfSize.y, 1.0));
                float2 dispersedCoord = d * grad * dispersionIntensity;

                half4 color = half4(0.0);
                half4 red = sampleClamped(refractedCoord + dispersedCoord);
                color.r += red.r / 3.5;
                color.a += red.a / 7.0;

                half4 orange = sampleClamped(refractedCoord + dispersedCoord * (2.0 / 3.0));
                color.r += orange.r / 3.5;
                color.g += orange.g / 7.0;
                color.a += orange.a / 7.0;

                half4 yellow = sampleClamped(refractedCoord + dispersedCoord * (1.0 / 3.0));
                color.r += yellow.r / 3.5;
                color.g += yellow.g / 3.5;
                color.a += yellow.a / 7.0;

                half4 green = sampleClamped(refractedCoord);
                color.g += green.g / 3.5;
                color.a += green.a / 7.0;

                half4 cyan = sampleClamped(refractedCoord - dispersedCoord * (1.0 / 3.0));
                color.g += cyan.g / 3.5;
                color.b += cyan.b / 3.0;
                color.a += cyan.a / 7.0;

                half4 blue = sampleClamped(refractedCoord - dispersedCoord * (2.0 / 3.0));
                color.b += blue.b / 3.0;
                color.a += blue.a / 7.0;

                half4 purple = sampleClamped(refractedCoord - dispersedCoord);
                color.r += purple.r / 7.0;
                color.b += purple.b / 3.0;
                color.a += purple.a / 7.0;

                glass = color;
            }
        }

        // Convert to straight RGB for vibrancy + optical tint, then re-premultiply cleanly.
        float3 baseRgb = glass.a > 0.001 ? glass.rgb / glass.a : glass.rgb;
        float luma = dot(baseRgb, float3(0.2126, 0.7152, 0.0722));
        baseRgb = clamp(mix(float3(luma), baseRgb, uSaturation), 0.0, 1.0);
        baseRgb = mix(baseRgb, uTint.rgb, clamp(uTint.a * uAmount, 0.0, 1.0));

        if (uHighlight > 0.5) {
            float px = max(uPixelScale, 1.0);
            float rimWidth = max(uRimWidth, 0.5) * px;
            float rimMask = smoothstep(-rimWidth * 1.45, -0.35 * px, sd) * smoothstep(0.6, -0.3 * px, sd);
            float2 dir = length(centered) > 0.001 ? centered / length(centered) : float2(0.0);
            float diag = abs(dot(dir, float2(-0.7071, -0.7071)));
            float specular = pow(diag, max(uRimExponent, 0.5));
            float rimIntensity = (uHairline + uRimStrength * (0.16 + 0.84 * specular)) * rimMask * uAmount;
            float3 rimColor = mix(float3(1.0), float3(0.93, 0.96, 1.0), uDark);
            baseRgb = clamp(baseRgb + rimColor * rimIntensity, 0.0, 1.0);

            float bevel = smoothstep(-uRefractionHeight * 0.45, -1.0, sd) * (1.0 - smoothstep(-2.0 * px, 0.0, sd));
            float bevelGlow = uBevelStrength * (0.25 + 0.75 * specular) * bevel * uAmount;
            baseRgb = clamp(baseRgb + rimColor * bevelGlow, 0.0, 1.0);
        }

        float outAlpha = clamp(glass.a * shape, 0.0, 1.0);
        return half4(baseRgb * outAlpha, outAlpha);
    }
"""

internal const val LiquidGlassIos27Shader = """
    uniform shader content;
    uniform float2 uSize;
    uniform float uRadius;
    uniform float uDensity;
    uniform float uRefractionPx;
    uniform float uBevelPx;
    uniform float uSaturation;
    uniform float uBrightness;
    uniform float4 uTint;
    uniform float uContrast;
    uniform float4 uRim;
    uniform float uRimAdded;
    uniform float2 uHairline;
    uniform float4 uMenuRim;
    uniform float4 uShineTurns0;
    uniform float4 uShineTurns1;
    uniform float4 uShineLit0;
    uniform float4 uShineLit1;
    uniform float uHighlight;
    uniform float uAmount;
    uniform float uDispersion;

    float sdRoundedRect(float2 centered, float2 halfSize, float radius) {
        float2 q = abs(centered) - (halfSize - float2(radius));
        return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    }

    float2 roundedBoxNormal(float2 centered, float2 halfSize, float radius) {
        float2 q = abs(centered) - (halfSize - float2(radius));
        float2 outward;
        if (q.x > 0.0 && q.y > 0.0) {
            outward = normalize(max(q, float2(0.0001)));
        } else {
            outward = q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
        }
        float2 signs = float2(centered.x >= 0.0 ? 1.0 : -1.0, centered.y >= 0.0 ? 1.0 : -1.0);
        return outward * signs;
    }

    half4 sampleClamped(float2 p) {
        float2 lo = float2(min(1.5, uSize.x * 0.25), min(1.5, uSize.y * 0.25));
        float2 hi = max(uSize - lo, lo);
        return content.eval(clamp(p, lo, hi));
    }

    float shineOverlap(float a, float b, float begin, float end) {
        return max(min(b, end) - max(a, begin), 0.0);
    }

    float shineAcross(float inset) {
        float dp = inset / max(uDensity, 0.001);
        float halfPixel = 0.5 / max(uDensity, 0.001);
        float a = max(dp - halfPixel, 0.0);
        float b = dp + halfPixel;
        float sum =
            shineOverlap(a, b, 0.0, 0.333333333) +
            0.70 * shineOverlap(a, b, 0.333333333, 0.666666667) +
            0.47 * shineOverlap(a, b, 0.666666667, 1.0) +
            0.18 * shineOverlap(a, b, 1.0, 1.666666667) +
            0.12 * shineOverlap(a, b, 1.666666667, 2.333333333) +
            0.085 * shineOverlap(a, b, 2.333333333, 3.0) +
            0.065 * shineOverlap(a, b, 3.0, 3.666666667) +
            0.045 * shineOverlap(a, b, 3.666666667, 4.333333333) +
            0.035 * shineOverlap(a, b, 4.333333333, 5.0);
        return sum / max(b - a, 0.0001);
    }

    float shineAround(float turn) {
        float4 next0 = float4(uShineTurns0.yzw, uShineTurns1.x);
        float3 next1 = uShineTurns1.yzw;
        float4 rise0 = float4(uShineLit0.yzw, uShineLit1.x) - uShineLit0;
        float3 rise1 = uShineLit1.yzw - uShineLit1.xyz;
        float4 progress0 = clamp(
            (turn - uShineTurns0) / max(next0 - uShineTurns0, float4(0.00001)),
            float4(0.0), float4(1.0)
        );
        float3 progress1 = clamp(
            (float3(turn) - uShineTurns1.xyz) / max(next1 - uShineTurns1.xyz, float3(0.00001)),
            float4(0.0).xyz, float4(1.0).xyz
        );
        return max(uShineLit0.x + dot(rise0, progress0) + dot(rise1, progress1), 0.0);
    }

    float menuLineStrength(float x, float2 halfSize, float radius) {
        float halfW = max(halfSize.x, 0.001);
        float shortest = min(halfSize.x, halfSize.y);
        float r = min(radius, shortest);
        float across = min(r / (2.0 * halfW), 0.4);
        float fraction = clamp(x / (halfW * 2.0), 0.0, 1.0);
        float fromSide = min(fraction, 1.0 - fraction);
        float firstStop = max(across * 0.25, 0.0001);
        float between = mix(uMenuRim.x, uMenuRim.y, clamp(fromSide / firstStop, 0.0, 1.0));
        return mix(
            between, uMenuRim.z,
            clamp((fromSide - firstStop) / max(across - firstStop, 0.0001), 0.0, 1.0)
        );
    }

    half4 main(float2 coord) {
        float2 halfSize = max(uSize * 0.5, float2(1.0));
        float2 centered = coord - halfSize;
        float radius = min(uRadius, min(halfSize.x, halfSize.y));
        float sd = sdRoundedRect(centered, halfSize, radius);
        if (sd > 1.0) {
            return half4(0.0);
        }
        float shape = smoothstep(0.6, -1.0, sd);
        float inset = max(-sd, 0.0);
        float2 normal = roundedBoxNormal(centered, halfSize, radius);

        float halfMinor = max(min(halfSize.x, halfSize.y), 1.0);
        float bevel = max(min(uBevelPx, halfMinor * 0.5), 1.0);
        float rise = 1.0 - clamp(inset / bevel, 0.0, 1.0);
        float depth = min(uRefractionPx * uAmount, halfMinor) * (1.0 - sqrt(max(1.0 - rise * rise, 0.0)));
        float2 shift = -normal * depth;
        half4 base = sampleClamped(coord + shift);
        if (uDispersion > 0.001 && depth > 0.01) {
            // Edge-only chromatic split: red/blue refract slightly more/less than green.
            float k = uDispersion * 0.6;
            base.r = sampleClamped(coord + shift * (1.0 + k)).r;
            base.b = sampleClamped(coord + shift * (1.0 - k)).b;
        }

        float alpha = float(base.a);
        if (alpha <= 0.0001) {
            return half4(0.0);
        }
        float3 color = float3(base.rgb) / alpha;
        const float3 luma = float3(0.2126, 0.7152, 0.0722);
        float gray = dot(color, luma);
        float effSat = mix(1.0, uSaturation, uAmount);
        float effBright = mix(1.0, uBrightness, uAmount);
        color = clamp(mix(float3(gray), color, effSat) * effBright, 0.0, 1.0);

        float clash = 0.0;
        if (abs(uContrast) > 0.0001) {
            float2 spread = halfSize * 0.6;
            half4 behind = sampleClamped(halfSize);
            behind += sampleClamped(halfSize + spread * float2(-0.3, -0.2));
            behind += sampleClamped(halfSize + spread * float2( 0.3, -0.2));
            behind += sampleClamped(halfSize + spread * float2(-0.3,  0.2));
            behind += sampleClamped(halfSize + spread * float2( 0.3,  0.2));
            behind *= 0.2;
            float behindAlpha = float(behind.a);
            if (behindAlpha > 0.001) {
                float behindLuma = dot(float3(behind.rgb) / behindAlpha, luma);
                float rawClash = clamp((sign(uContrast) * (dot(uTint.rgb, luma) - behindLuma) - 0.3) / 0.5, 0.0, 1.0);
                clash = rawClash * smoothstep(0.0, 0.25, behindAlpha);
            }
        }

        float cover = clamp((uTint.a + (1.0 - uTint.a) * clash * abs(uContrast)) * uAmount, 0.0, 1.0);
        float3 rgb = mix(color, uTint.rgb, cover);

        if (uHighlight > 0.5) {
            float px = max(uDensity, 1.0);
            if (uRim.x > 0.0001) {
                float rise2 = normal.y * normal.y;
                float rise4 = rise2 * rise2;
                float rise16 = rise4 * rise4 * rise4 * rise4;
                float facing = mix(rise2, 0.5 * rise2 * abs(normal.y) * (1.0 + rise16), uRim.w);
                float inner = max(inset - 0.67 * px, 0.0);
                float band = clamp(1.0 - inner / max(uRim.y * px, 0.001), 0.0, 1.0);
                float tail = clamp(1.0 - inner / max(4.5 * px, 0.001), 0.0, 1.0);
                float shine = min(uRim.x * uAmount * facing * mix(band, tail, uRim.z), 1.0);
                rgb += (float3(1.0) - (1.0 - uRimAdded) * rgb) * shine;
            }

            float line = clamp((0.67 * px - inset) + 0.5, 0.0, 1.0) * uAmount;
            float darken = mix(uHairline.x, uHairline.y, pow(abs(normal.x), 3.0));
            darken = max(darken, menuLineStrength(coord.x, halfSize, radius));
            if ((uHairline.x > 0.0 || uHairline.y > 0.0 ||
                 max(uMenuRim.x, max(uMenuRim.y, uMenuRim.z)) > 0.0) && line > 0.0) {
                half4 behindSample = sampleClamped(coord - normal * max(1.5 * px, 1.5));
                float behindAlpha = float(behindSample.a);
                float3 under = behindAlpha > 0.0001 ? float3(behindSample.rgb) / behindAlpha : rgb;
                float3 reduced = max(under - float3(0.298), 0.22 * under);
                rgb = mix(rgb, mix(under, reduced, clamp(darken, 0.0, 1.0)), line);
            }

            if (uMenuRim.w > 0.0 && inset < 5.0 * px + 1.0) {
                float turn = atan(abs(centered.x), abs(centered.y));
                rgb += float3(shineAround(turn) * shineAcross(inset) * uAmount);
            }
        }

        rgb = clamp(rgb, float3(0.0), float3(1.0));
        float outAlpha = clamp(alpha * shape, 0.0, 1.0);
        return half4(half3(rgb * outAlpha), half(outAlpha));
    }
"""

internal const val LiquidGlassPanelShader = LiquidGlassIos27Shader
