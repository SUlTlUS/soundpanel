package dev.glass.soundbar

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zeaze.tianyinwallpaper.backdrop.backdrops.layerBackdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.rememberLayerBackdrop
import com.zeaze.tianyinwallpaper.catalog.components.LiquidButtonStyle
import dev.liquidglass.GlassButton
import dev.liquidglass.coui.CouiToolbar
import dev.liquidglass.ios27.Ios27AndroidDesignBehavior
import dev.liquidglass.ios27.Ios27PageContent
import dev.liquidglass.ios27.Ios27PageHeader
import dev.liquidglass.ios27.Ios27Tokens
import dev.liquidglass.ios27.LocalIos27PageColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val SponsorBackButtonStyle = LiquidButtonStyle(
    height = 44.dp, horizontalPadding = 0.dp, contentSpacing = 0.dp,
    blurRadius = 6.dp, lensRadiusX = 30.dp, lensRadiusY = 21.dp,
)

private val TiltSpringSpec = spring<Float>(dampingRatio = 0.78f, stiffness = 380f)
private val ScaleSpringSpec = spring<Float>(dampingRatio = 0.72f, stiffness = 360f)

private const val LiquidRippleAgsl = """
    uniform shader composable;
    uniform float2 uOrigin;
    uniform float uTime;
    uniform float uAmplitude;
    uniform float uFrequency;
    uniform float uDecay;
    uniform float uSpeed;

    half4 main(float2 fragCoord) {
        float dist = length(fragCoord - uOrigin);
        float delay = dist / max(uSpeed, 1.0);
        float time = max(0.0, uTime - delay);
        float rippleAmount = uAmplitude * sin(uFrequency * time) * exp(-uDecay * time);
        float2 dir = dist > 0.001 ? (fragCoord - uOrigin) / dist : float2(0.0, 0.0);
        float2 sampleCoord = fragCoord + rippleAmount * dir;
        half4 color = composable.eval(sampleCoord);
        float crest = 0.22 * (rippleAmount / max(uAmplitude, 0.001)) * color.a;
        color.rgb = clamp(color.rgb + crest, half3(0.0), half3(color.a));
        return color;
    }
"""

private class SponsorTiltState {
    val tiltX = Animatable(0f)
    val tiltY = Animatable(0f)
    val scale = Animatable(1f)
    val shadowDp = Animatable(14f)
    var dragging = false
    var lastGyroX = 0f
    var lastGyroY = 0f
}

/** Secondary settings page displaying the author's WeChat appreciation QR code. */
@Composable
internal fun SponsorPage(dark: Boolean, onBack: () -> Unit) {
    val colors = LocalIos27PageColors.current
    val native = LocalSettingsAppearance.current.native != null
    val systemDensity = LocalDensity.current
    val topInset = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val scrollState = rememberScrollState()
    val backdrop = if (native) null else rememberLayerBackdrop { drawRect(colors.page); drawContent() }

    Box(
        Modifier.fillMaxSize().background(colors.page)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
    ) {
        Ios27AndroidDesignBehavior(systemDensity) {
            Box(Modifier.fillMaxSize()) {
                val source = if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop)
                Box(Modifier.fillMaxSize().background(colors.page).then(source)) {
                    Ios27PageContent(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(top = topInset + Ios27Tokens.CompactHeaderHeight.dp, bottom = 32.dp),
                    ) {
                        Ios27PageHeader("赞助", subtitle = "如果这个模块对你有帮助，欢迎请作者喝杯咖啡", compact = false)
                        SponsorQrCard()
                    }
                }
                SettingsTopProgressiveBlur(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    backdrop = backdrop,
                    scrollState = scrollState,
                    isLightTheme = !dark,
                    surfaceColor = colors.page,
                    appBarHeight = topInset,
                )
                if (native) {
                    CouiToolbar(
                        title = "",
                        onNavigationClick = onBack,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = topInset),
                    )
                } else {
                    Box(Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = topInset + 6.dp)) {
                        GlassButton(
                            onClick = onBack,
                            backdrop = backdrop,
                            modifier = Modifier.size(44.dp).semantics { contentDescription = "返回" },
                            style = SponsorBackButtonStyle,
                            height = 44.dp,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = colors.label,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SponsorQrCard() {
    val colors = LocalIos27PageColors.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val state = remember { SponsorTiltState() }
    BindGyroTilt(state)
    val rippleShader = remember { RuntimeShader(LiquidRippleAgsl) }
    val rippleOrigin = remember { floatArrayOf(0f, 0f) }
    val rippleTime = remember { Animatable(0f) }
    val cardShape = RoundedCornerShape(Ios27Tokens.GroupRadius.dp)

    fun triggerRipple(origin: Offset) {
        rippleOrigin[0] = origin.x
        rippleOrigin[1] = origin.y
        scope.launch {
            rippleTime.snapTo(0f)
            rippleTime.animateTo(1.35f, tween(durationMillis = 1350, easing = LinearEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val pointerId = down.id
                    state.dragging = true
                    val (downX, downY) = normalizedCardTilt(down.position, size)
                    scope.launch { state.scale.animateTo(0.985f, ScaleSpringSpec) }
                    scope.launch { state.shadowDp.animateTo(24f, ScaleSpringSpec) }
                    scope.launch { state.tiltX.animateTo(downX, TiltSpringSpec) }
                    scope.launch { state.tiltY.animateTo(downY, TiltSpringSpec) }
                    triggerRipple(down.position)
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            val (x, y) = normalizedCardTilt(change.position, size)
                            scope.launch { state.tiltX.snapTo(x) }
                            scope.launch { state.tiltY.snapTo(y) }
                            change.consume()
                        }
                    } finally {
                        state.dragging = false
                        scope.launch { state.scale.animateTo(1f, ScaleSpringSpec) }
                        scope.launch { state.shadowDp.animateTo(14f, ScaleSpringSpec) }
                        scope.launch { state.tiltX.animateTo(state.lastGyroX, TiltSpringSpec) }
                        scope.launch { state.tiltY.animateTo(state.lastGyroY, TiltSpringSpec) }
                    }
                }
            }
            .graphicsLayer {
                rotationX = -state.tiltY.value * 14f
                rotationY = state.tiltX.value * 14f
                val s = state.scale.value
                scaleX = s
                scaleY = s
                cameraDistance = 14f * density
                shadowElevation = state.shadowDp.value.dp.toPx()
                shape = cardShape
                clip = true
            }
            .background(colors.group),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val time = rippleTime.value
                    renderEffect = if (rippleTime.isRunning) {
                        rippleShader.setFloatUniform("uOrigin", rippleOrigin[0], rippleOrigin[1])
                        rippleShader.setFloatUniform("uTime", time)
                        rippleShader.setFloatUniform("uAmplitude", 18f)
                        rippleShader.setFloatUniform("uFrequency", 18f)
                        rippleShader.setFloatUniform("uDecay", 6.0f)
                        rippleShader.setFloatUniform("uSpeed", 1300f)
                        RenderEffect.createRuntimeShaderEffect(rippleShader, "composable").asComposeRenderEffect()
                    } else {
                        null
                    }
                }
                .background(colors.group)
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .padding(16.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.sponsor_wechat_qr),
                        contentDescription = "微信赞赏码",
                        modifier = Modifier.size(240.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                Text(
                    text = "微信扫一扫",
                    style = Ios27Tokens.Type.Footnote,
                    color = colors.secondaryLabel,
                )
            }
        }
    }
}

private fun normalizedCardTilt(position: Offset, size: IntSize): Pair<Float, Float> {
    if (size.width <= 0 || size.height <= 0) return 0f to 0f
    val x = ((position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
    val y = ((position.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
    return x to y
}

@Composable
private fun BindGyroTilt(state: SponsorTiltState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    DisposableEffect(context, state) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (manager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }
        val rotationMatrix = FloatArray(9)
        var basePitch: Float? = null
        var baseRoll: Float? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ux: Float
                val uy: Float
                val uz: Float
                if (sensor.type == Sensor.TYPE_GRAVITY) {
                    ux = event.values[0]
                    uy = event.values[1]
                    uz = event.values[2]
                } else {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    ux = rotationMatrix[6]
                    uy = rotationMatrix[7]
                    uz = rotationMatrix[8]
                }
                if (!ux.isFinite() || !uy.isFinite() || !uz.isFinite()) return
                val pitch = atan2(uy, uz)
                val roll = atan2(-ux, hypot(uy, uz))
                val zeroPitch = basePitch ?: pitch.also { basePitch = it }
                val zeroRoll = baseRoll ?: roll.also { baseRoll = it }
                val x = (angleDelta(roll, zeroRoll) / 0.35f).coerceIn(-1f, 1f)
                val y = (angleDelta(pitch, zeroPitch) / 0.35f).coerceIn(-1f, 1f)
                state.lastGyroX = x
                state.lastGyroY = y
                if (!state.dragging) {
                    if (abs(x - state.tiltX.targetValue) > 0.005f) {
                        scope.launch { state.tiltX.animateTo(x, TiltSpringSpec) }
                    }
                    if (abs(y - state.tiltY.targetValue) > 0.005f) {
                        scope.launch { state.tiltY.animateTo(y, TiltSpringSpec) }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME, Handler(Looper.getMainLooper()))
        onDispose { manager.unregisterListener(listener) }
    }
}

private fun angleDelta(current: Float, base: Float): Float = atan2(sin(current - base), cos(current - base))
