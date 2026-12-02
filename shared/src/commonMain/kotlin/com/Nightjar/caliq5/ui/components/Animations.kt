package com.Nightjar.caliq5.ui.components

import androidx.compose.ui.composed

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.Nightjar.caliq5.theme.isAppInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Elastic bounce/overscroll and Samsung One UI Reachability handler on vertical scrolling.
 * - Bidirectional overscroll stretch (top pull-down and bottom pull-up) across all phone screens.
 * - Samsung One UI Reachability with smooth resistance curve (no harsh threshold barrier).
 * - Immediate collapse to 0f on virtual keyboard (IME) open so input fields stay visible.
 */
fun Modifier.elasticOverscroll(
    oneUiReachabilityEnabled: Boolean = true,
    maxStretchRatio: Float = 0.10f
): Modifier = composed {
    val density = androidx.compose.ui.platform.LocalDensity.current
    var componentHeight by remember { mutableStateOf(0f) }
    val overscrollOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var snapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // When virtual keyboard appears, reachability MUST immediately collapse to 0f
    val isImeVisible = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density) > 0
    androidx.compose.runtime.LaunchedEffect(isImeVisible) {
        if (isImeVisible) {
            snapJob?.cancel()
            overscrollOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val maxRestingTarget = with(density) {
        val calculated = if (componentHeight > 0) componentHeight * 0.28f else 180.dp.toPx()
        calculated.coerceIn(140.dp.toPx(), 220.dp.toPx())
    }
    val maxAllowedPull = maxRestingTarget * 1.35f
    val maxBottomStretch = with(density) { 75.dp.toPx() }
    val reachabilityThreshold = maxRestingTarget * 0.45f

    val nestedScrollConnection = remember(componentHeight, maxRestingTarget, isImeVisible, oneUiReachabilityEnabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    val current = overscrollOffset.value
                    // If we have top overscroll/reachability (current > 0) and user scrolls up (available.y < 0):
                    if (current > 0f && available.y < 0f) {
                        val newOffset = (current + available.y).coerceAtLeast(0f)
                        val consumedY = newOffset - current
                        snapJob?.cancel()
                        snapJob = scope.launch { overscrollOffset.snapTo(newOffset) }
                        return Offset(0f, consumedY)
                    }
                    // If we have bottom stretch (current < 0) and user scrolls down (available.y > 0):
                    if (current < 0f && available.y > 0f) {
                        val newOffset = (current + available.y).coerceAtMost(0f)
                        val consumedY = newOffset - current
                        snapJob?.cancel()
                        snapJob = scope.launch { overscrollOffset.snapTo(newOffset) }
                        return Offset(0f, consumedY)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val delta = available.y
                if (source == NestedScrollSource.UserInput && !isImeVisible) {
                    val current = overscrollOffset.value

                    // 1. Top pull-down (Overscroll Stretch & Samsung One UI Reachability)
                    if (delta > 0f) {
                        val pullProgress = (current / maxAllowedPull).coerceIn(0f, 1f)
                        val resistance = (0.55f * (1f - pullProgress * pullProgress)).coerceIn(0.12f, 0.55f)
                        val target = (current + delta * resistance).coerceAtMost(maxAllowedPull)
                        snapJob?.cancel()
                        snapJob = scope.launch { overscrollOffset.snapTo(target) }
                        return Offset(0f, delta)
                    }
                    // 2. Bottom stretch upwards (when content reached end and user pulls up)
                    else if (delta < 0f && current <= 0f) {
                        val stretchProgress = (-current / maxBottomStretch).coerceIn(0f, 1f)
                        val resistance = (0.45f * (1f - stretchProgress * stretchProgress)).coerceIn(0.10f, 0.45f)
                        val target = (current + delta * resistance).coerceAtLeast(-maxBottomStretch)
                        snapJob?.cancel()
                        snapJob = scope.launch { overscrollOffset.snapTo(target) }
                        return Offset(0f, delta)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val current = overscrollOffset.value
                if (current > 0f) {
                    val targetValue = if (!oneUiReachabilityEnabled || isImeVisible || available.y < -350f) {
                        0f
                    } else if (available.y > 600f || current >= reachabilityThreshold) {
                        maxRestingTarget
                    } else {
                        0f
                    }

                    overscrollOffset.animateTo(
                        targetValue = targetValue,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    return available
                } else if (current < 0f) {
                    overscrollOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.80f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    this
        .onSizeChanged { componentHeight = it.height.toFloat() }
        .nestedScroll(nestedScrollConnection)
        .graphicsLayer {
            translationY = overscrollOffset.value
        }
}

/**
 * Fluid staggered sliding animation on screen load and quick navigations.
 * Replays smoothly on every navigation with an elegant, moist (Fluid) spring motion.
 */
val LocalScreenNavigationTrigger = androidx.compose.runtime.compositionLocalOf { 0L }

/**
 * Fluid staggered sliding animation on screen load and quick navigations.
 * Replays smoothly on every navigation with an elegant, moist (Fluid) spring motion,
 * while preserving lazy scroll stability without re-triggering during scrolling.
 */
fun Modifier.popInOnInitialLoad(index: Int = 0): Modifier = composed {
    val currentNavTrigger = LocalScreenNavigationTrigger.current
    var lastTrigger by rememberSaveable { mutableStateOf(-1L) }
    val alreadyAnimated = lastTrigger == currentNavTrigger
    val animProgress = remember(currentNavTrigger) { Animatable(if (alreadyAnimated) 1f else 0f) }

    LaunchedEffect(currentNavTrigger) {
        if (!alreadyAnimated) {
            if (index > 0) {
                kotlinx.coroutines.delay((index * 65L).coerceAtMost(450L))
            }
            lastTrigger = currentNavTrigger
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    this.graphicsLayer {
        val progress = animProgress.value.coerceIn(0f, 1f)
        if (progress < 1f) {
            this.alpha = progress
            this.translationY = (1f - progress) * 26.dp.toPx()
            this.scaleX = 0.96f + 0.04f * progress
            this.scaleY = 0.96f + 0.04f * progress
            this.clip = false
        } else {
            this.alpha = 1f
            this.translationY = 0f
            this.scaleX = 1f
            this.scaleY = 1f
        }
    }
}


/**
 * Authentic 2.5D & 3D Specular Curved & Cloudy Glassmorphism & Neumorphism Card modifier.
 * Uses drawWithContent to create smooth, cloudy specular highlights and soft ambient bevel shadows
 * strictly adhering to the card's shape and inverting cleanly with the theme:
 * - Dark Mode: Luminous cloudy white specular sheen with soft frosted ambient glow.
 * - Light Mode: Crisp dark slate claymorphic/neumorphic bevel with soft ambient depth.
 */
@Composable
fun Modifier.glassFrame3D(
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 4.dp,
    borderWidth: Dp = 1.3.dp,
    hasInnerGlow: Boolean = false
): Modifier = composed {
    val isHighPerf = com.Nightjar.caliq5.utils.rememberIsHighPerformanceDevice()
    val isDark = isAppInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    
    if (!isHighPerf) {
        // Adaptive Graceful Degradation for low-RAM / low-end devices:
        // Render a clean, crisp, lightweight border with zero dropped frames
        return@composed this
            .clip(shape)
            .border(
                androidx.compose.foundation.BorderStroke(borderWidth, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.50f)),
                shape = shape
            )
    }

    // Base 3D colors strictly inverting with theme
    val baseColor = if (isDark) Color.White else Color.Black

    val topHighlight = baseColor.copy(alpha = if (isDark) 0.55f else 0.22f)
    val midBevel = baseColor.copy(alpha = if (isDark) 0.28f else 0.32f)
    val bottomShadow = androidx.compose.ui.graphics.Color.Black.copy(alpha = if (isDark) 0.8f else 0.48f) // TRUE DEPTH SHADOW
    
    val tintBase = MaterialTheme.colorScheme.primary.copy(
        alpha = if (isDark) (if (hasInnerGlow) 0.14f else 0.04f) else (if (hasInnerGlow) 0.06f else 0.02f)
    )

    this
        .clip(shape)
        .drawWithCache {
            val radiusPx = cornerRadius.toPx()
            val w = size.width
            val h = size.height

            // 1. Soft cloudy 3D ambient specular sheen from top-left
            val cloudySheen = Brush.radialGradient(
                colors = listOf(
                    baseColor.copy(alpha = if (isDark) 0.14f else 0.06f),
                    Color.Transparent
                ),
                center = Offset(0f, 0f),
                radius = kotlin.math.max(w, h) * 0.75f
            )

            // 2. Authentic 3D Slanted/Bent Specular Bevel Border (Smooth, Anti-Aliased 360°)
            val outer3DBrush = Brush.linearGradient(
                colors = listOf(topHighlight, midBevel, bottomShadow),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
            val strokeStyle = Stroke(width = borderWidth.toPx())

            onDrawWithContent {
                // Draw card background & content first
                drawContent()

                // Soft cloudy 3D ambient specular sheen
                drawRoundRect(
                    brush = cloudySheen,
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx)
                )

                // Ambient inner tint if enabled
                if (hasInnerGlow) {
                    drawRoundRect(
                        color = tintBase,
                        size = size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx)
                    )
                }

                // 3D Bevel border
                drawRoundRect(
                    brush = outer3DBrush,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx),
                    style = strokeStyle
                )
            }
        }
}



/**
 * Wrapper for backward compatibility if needed, falling back to glassFrame3D
 */
@Composable
fun Modifier.neumorphicGlassCard(
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 4.dp,
    borderWidth: Dp = 1.4.dp
): Modifier = this.glassFrame3D(cornerRadius, elevation, borderWidth)

@Composable
fun Modifier.neumorphic3D(interactionSource: MutableInteractionSource): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)
    )
    val shadowElevation by animateFloatAsState(
        targetValue = if (isPressed) 2f else 8f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)
    )
    return this
        .scale(scale)
        .shadow(shadowElevation.dp, RoundedCornerShape(16.dp))
}

/**
 * Fluid multi-phase animated title:
 * 1. Stays at rest for 2 seconds in its original theme color and font.
 * 2. Sweeps a bright specular gleam across the letters.
 * 3. Fluidly transitions into an iridescent chromatic color wave with ultra-soft easing.
 * 4. Dissolves seamlessly back into the resting state in an infinite smooth loop.
 */
@Composable
fun ShimmeringAppTitle(
    text: String = "حاسبة الإعفاء والسعي",
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineSmall.copy(
        fontWeight = FontWeight.Bold,
        fontFamily = com.Nightjar.caliq5.theme.ReemKufiFontFamily
    ),
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center
) {
    val transition = rememberInfiniteTransition(label = "fluid_title_cycle_trans")

    val cycleTime by transition.animateFloat(
        initialValue = 0f,
        targetValue = 7500f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cycle_time_ms"
    )

    val defaultColor = MaterialTheme.colorScheme.primary
    val baseColor = if (style.color != Color.Unspecified) style.color else defaultColor

    val baseColors = listOf(
        Color(0xFF9C27B0), // Vivid Purple
        Color(0xFF3F51B5), // Indigo
        Color(0xFF00BCD4), // Cyan
        Color(0xFFFFB300), // Amber Gold
        Color(0xFFFF4081), // Pink
        Color(0xFF00E676), // Emerald
        Color(0xFF9C27B0)  // Loop
    )

    val currentBrush = when {
        // Phase 1: 2 Seconds Solid Rest in original color
        cycleTime < 2000f -> {
            Brush.linearGradient(listOf(baseColor, baseColor))
        }

        // Phase 2: Bright Specular Gleam Sweep across base color (~1.6s)
        cycleTime < 3600f -> {
            val p = ((cycleTime - 2000f) / 1600f).coerceIn(0f, 1f)
            val gleamOffset = -300f + p * 1200f
            Brush.linearGradient(
                colors = listOf(
                    baseColor,
                    baseColor,
                    Color.White.copy(alpha = 0.96f),
                    Color(0xFFFFF9C4),
                    baseColor,
                    baseColor
                ),
                start = Offset(gleamOffset, 0f),
                end = Offset(gleamOffset + 350f, 80f)
            )
        }

        // Phase 3: Fluid Chromatic Wave with Soft Blend (~2.6s)
        cycleTime < 6200f -> {
            val p = ((cycleTime - 3600f) / 2600f).coerceIn(0f, 1f)
            val waveOffset = -250f + p * 1100f
            val shift = (p * 5).toInt()
            val blendFactor = (kotlin.math.sin(p * kotlin.math.PI)).toFloat().coerceIn(0f, 1f)
            
            val c1 = lerp(baseColor, baseColors[shift % baseColors.size], blendFactor)
            val c2 = lerp(baseColor, baseColors[(shift + 1) % baseColors.size], blendFactor)
            val c3 = lerp(baseColor, Color.White.copy(alpha = 0.95f), blendFactor)
            val c4 = lerp(baseColor, baseColors[(shift + 3) % baseColors.size], blendFactor)
            val c5 = lerp(baseColor, baseColors[(shift + 4) % baseColors.size], blendFactor)

            Brush.linearGradient(
                colors = listOf(c1, c2, c3, c4, c5),
                start = Offset(waveOffset, 0f),
                end = Offset(waveOffset + 420f, 120f)
            )
        }

        // Phase 4: Seamless Dissolve Back to Base Color (~1.3s)
        else -> {
            val p = ((cycleTime - 6200f) / 1300f).coerceIn(0f, 1f)
            val fadeBlend = (1f - p).coerceIn(0f, 1f)
            val c1 = lerp(baseColor, baseColors[0], fadeBlend)
            val c2 = lerp(baseColor, baseColors[2], fadeBlend)
            Brush.linearGradient(
                colors = listOf(c1, c2, baseColor)
            )
        }
    }

    Text(
        text = text,
        style = style.copy(brush = currentBrush),
        modifier = modifier,
        textAlign = textAlign
    )
}

@Composable
fun ShimmeringText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer_text_trans")
    val translateAnim by transition.animateFloat(
        initialValue = -500f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_text_offset"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val shimmerColors = listOf(
        primaryColor,
        Color.White.copy(alpha = 0.95f),
        primaryColor
    )

    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnim, translateAnim),
        end = Offset(translateAnim + 300f, translateAnim + 300f)
    )

    Text(
        text = text,
        style = style.copy(brush = brush),
        modifier = modifier
    )
}

@Composable
fun MorphingStarLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 48.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "m3_expressive_loading")

    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val morphProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "morph"
    )

    // Squishy elastic breathing (stretch & squash)
    val scaleX by infiniteTransition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scaleX"
    )
    val scaleY by infiniteTransition.animateFloat(
        initialValue = 1.16f,
        targetValue = 0.84f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scaleY"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationZ = rotation
                this.scaleX = scaleX
                this.scaleY = scaleY
            },
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = minOf(this.size.width, this.size.height) / 2.25f
            
            // Draw multi-lobed expressive star / morphing blossom
            val path = androidx.compose.ui.graphics.Path()
            val points = 8
            val innerRadius = radius * (0.52f + 0.36f * morphProgress)
            val outerRadius = radius

            for (i in 0 until points * 2) {
                val r = if (i % 2 == 0) outerRadius else innerRadius
                val angle = (i * kotlin.math.PI / points)
                val x = center.x + (r * kotlin.math.cos(angle)).toFloat()
                val y = center.y + (r * kotlin.math.sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()

            // Soft radiant ambient glow
            drawPath(
                path = path,
                color = color.copy(alpha = 0.22f),
                style = Stroke(
                    width = 8.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
            // Vibrant primary stroke
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = 3.6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
            // Inner pulsating core
            drawCircle(
                color = color.copy(alpha = 0.85f),
                radius = radius * (0.22f + 0.08f * (1f - morphProgress)),
                center = center
            )
        }
    }
}


// Instant Neural Expressive 3D Shadow (Cloudy/Ambient Theme Glow)
fun Modifier.neuralExpressiveShadow(
    cornerRadius: androidx.compose.ui.unit.Dp = 28.dp,
    elevation: androidx.compose.ui.unit.Dp = 14.dp,
    tintColor: androidx.compose.ui.graphics.Color? = null
): Modifier = composed {
    val isDark = isAppInDarkTheme()
    val themeColor = tintColor ?: MaterialTheme.colorScheme.primary
    
    // Neural Expressive M3E: Theme-tinted cloudy ambient + directional elevation
    val ambientColor = if (isDark) themeColor.copy(alpha = 0.35f) else themeColor.copy(alpha = 0.16f)
    val spotColor = if (isDark) themeColor.copy(alpha = 0.48f) else themeColor.copy(alpha = 0.24f)
    
    this.shadow(
        elevation = elevation,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius),
        ambientColor = ambientColor,
        spotColor = spotColor,
        clip = false
    )
}

/**
 * 100% Instant 4-sided Neural Expressive ambient depth.
 * Renders directly on Canvas via drawBehind with continuous 5-step quadratic diffusion falloff:
 * - Zero RenderNode frame lag during scrolling or screen transitions.
 * - Zero rectangular / sharp bounding box artifacts.
 * - Soft ambient cloudy theme glow strictly mirroring cornerRadius from all 4 sides.
 * - No hard/solid borders.
 */
/**
 * 4-sided Neural Expressive ambient elevation glow.
 * Creates an authentic floating 3D depth underneath the capsule/card tinted with the element's OWN theme color (Tone-on-tone).
 * When [hasSaltMotes] is true, renders organic floating salt motes around the perimeter in 360° (حبات الملح العضوية).
 */
fun Modifier.neuralAmbientGlow(
    cornerRadius: androidx.compose.ui.unit.Dp = 28.dp,
    elevation: androidx.compose.ui.unit.Dp = 6.dp,
    tintColor: androidx.compose.ui.graphics.Color? = null,
    hasSaltMotes: Boolean = false
): Modifier = composed {
    val isDark = isAppInDarkTheme()
    val themeColor = tintColor ?: MaterialTheme.colorScheme.primary
    val baseShadowColor = if (isDark) {
        themeColor.copy(alpha = 0.25f)
    } else {
        themeColor.copy(alpha = 0.20f)
    }

    this.drawBehind {
        val rPx = cornerRadius.toPx()
        val ePx = elevation.toPx()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawBehind

        // Zero drop shadows: only pure organic salt motes (حبات الملح) floating 360° around the card
        if (hasSaltMotes) {
            val cr = rPx.coerceAtMost(minOf(w, h) / 2f)
            val moteCount = 28
            val moteAlpha = if (isDark) 0.55f else 0.40f
            for (idx in 0 until moteCount) {
                val angle = (idx.toFloat() / moteCount) * (2f * kotlin.math.PI.toFloat())
                val cosA = kotlin.math.cos(angle)
                val sinA = kotlin.math.sin(angle)
                val dist = ePx * (0.25f + 0.65f * ((idx * 7) % 11) / 10f)
                val px = if (cosA >= 0) w - cr + cosA * (cr + dist) else cr + cosA * (cr + dist)
                val py = if (sinA >= 0) h - cr + sinA * (cr + dist) else cr + sinA * (cr + dist)
                val pRadius = 1.0f + 0.8f * ((idx * 3) % 5) / 4f
                val pAlpha = (moteAlpha * (0.80f + 0.20f * ((idx * 5) % 7) / 6f)).coerceIn(0.25f, 0.65f)

                drawCircle(
                    color = themeColor.copy(alpha = pAlpha),
                    radius = pRadius,
                    center = Offset(px, py)
                )
            }
        }
    }
}


/**
 * Longitudinal Sheen (اللمحة الطولية الخفيفة 10%):
 * 10% white in Dark mode, 9-10% subtle black in Light mode fading smoothly down from the top.
 * Applied to the bottom navigation bar, side rail, and cards.
 */
fun Modifier.longitudinalSheen(
    cornerRadius: androidx.compose.ui.unit.Dp = 24.dp,
    shape: androidx.compose.ui.graphics.Shape? = null
): Modifier = composed {
    val isDark = isAppInDarkTheme()
    val effectiveShape = shape ?: RoundedCornerShape(cornerRadius)

    this
        .clip(effectiveShape)
        .drawWithCache {
            val radiusPx = cornerRadius.toPx()
            val sheenColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
            val sheenBrush = Brush.verticalGradient(
                0.0f to sheenColor,
                (if (isDark) 0.18f else 0.22f) to Color.Transparent,
                1.0f to Color.Transparent
            )

            onDrawWithContent {
                drawContent()
                drawRoundRect(
                    brush = sheenBrush,
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx)
                )
            }
        }
}

/**
 * 3D Convex Curvature (تحدب واعوجاج أحجار البحر العضوي الناعم Sea Glass & Sea Stone):
 * - Creates an authentic convex volume with organic curvature using the element's OWN theme color (Tone-on-tone).
 * - Gentle top light crest (لمحة نورية علوية ناعمة) fading naturally into the body.
 * - Gentle lower depth using the same theme color (من جنس اللون) giving real stone volume without any black/muddy shadow.
 * - Zero harsh white specular lines, zero solid borders, zero external drop shadows. Pure sea-glass volumetric depth.
 */
fun Modifier.expressive3DCurvature(
    cornerRadius: Dp = 28.dp,
    shape: Shape? = null,
    tintColor: Color? = null
): Modifier = composed {
    val isDark = isAppInDarkTheme()
    val effectiveShape = shape ?: RoundedCornerShape(cornerRadius)
    val themeColor = tintColor ?: MaterialTheme.colorScheme.primary

    this
        .clip(effectiveShape)
        .drawWithCache {
            val radiusPx = cornerRadius.toPx()
            val w = size.width
            val h = size.height

            // 1. Elevated Sea Stone 3D Convex Volume: Rich tone-on-tone specular crest (من جنس ولون الثيم نفسه مع عمق سفلي)
            val crestColor = if (isDark) {
                Color(
                    red = (themeColor.red * 0.55f + 0.45f).coerceIn(0f, 1f),
                    green = (themeColor.green * 0.55f + 0.45f).coerceIn(0f, 1f),
                    blue = (themeColor.blue * 0.55f + 0.45f).coerceIn(0f, 1f),
                    alpha = 0.55f
                )
            } else {
                Color(
                    red = (themeColor.red * 0.35f + 0.65f).coerceIn(0f, 1f),
                    green = (themeColor.green * 0.35f + 0.65f).coerceIn(0f, 1f),
                    blue = (themeColor.blue * 0.35f + 0.65f).coerceIn(0f, 1f),
                    alpha = 0.65f
                )
            }
            val midCurveColor = themeColor.copy(alpha = if (isDark) 0.28f else 0.32f)
            val bottomDepthColor = themeColor.copy(alpha = if (isDark) 0.30f else 0.22f)

            val volumeBrush = Brush.verticalGradient(
                0.0f to crestColor,
                0.20f to midCurveColor,
                0.60f to Color.Transparent,
                1.0f to bottomDepthColor
            )

            // 2. Pronounced 3D Organic Pebble Curvature embracing the edges (تحدب واعوجاج مجسم أصيل)
            val perimeterCurvature = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    themeColor.copy(alpha = if (isDark) 0.24f else 0.30f)
                ),
                center = Offset(w * 0.5f, h * 0.25f),
                radius = kotlin.math.max(w, h) * 0.80f
            )

            onDrawWithContent {
                // 1. رسم التحدب الحجمي العضوي والتدرج بالخلفية أولاً (خلف الأيقونات والنصوص)
                drawRoundRect(
                    brush = volumeBrush,
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx)
                )
                drawRoundRect(
                    brush = perimeterCurvature,
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx)
                )

                // 2. رسم محتوى الكارت والنصوص والأيقونات فوق الخلفية تماماً لضمان نقاء وظهور الأيقونة
                drawContent()
            }
        }
}



/**
 * Frosted Organic Capsule (تصميم الكبسولة الزجاجية العضوية بنسيج ملحي ناعم وتحدب ثلاثي الأبعاد):
 * - 25% translucent frosted glass surface tinted dynamically with theme color.
 * - Fine stippled / granular salt-mote tactile texture distributed evenly across the capsule.
 * - Gentle 3D convex volume with top specular crest highlight and bottom soft radiance.
 * - Zero heavy drop shadows (بدون ظلال التي في الصور).
 * - Fully adaptive across all themes in Light and Dark modes.
 */
fun Modifier.frostedOrganicCapsule(
    shape: Shape = CircleShape,
    cornerRadius: Dp = 36.dp,
    tintColor: Color? = null,
    alpha: Float = 0.25f
): Modifier = composed {
    val isDark = isAppInDarkTheme()
    val themeColor = tintColor ?: MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface

    // 25% translucent frosted base tinted naturally with theme and surface (مطابق للصور مع شفافية 25%)
    val capsuleBg = if (isDark) {
        Color(
            red = surfaceColor.red * 0.55f + themeColor.red * 0.45f,
            green = surfaceColor.green * 0.55f + themeColor.green * 0.45f,
            blue = surfaceColor.blue * 0.55f + themeColor.blue * 0.45f,
            alpha = alpha
        )
    } else {
        Color(
            red = surfaceColor.red * 0.35f + themeColor.red * 0.65f,
            green = surfaceColor.green * 0.35f + themeColor.green * 0.65f,
            blue = surfaceColor.blue * 0.35f + themeColor.blue * 0.65f,
            alpha = alpha
        )
    }

    this
        .clip(shape)
        .background(capsuleBg)
        .drawWithCache {
            val w = size.width
            val h = size.height
            val radiusPx = cornerRadius.toPx().coerceAtMost(minOf(w, h) / 2f)
            val isHorizontal = w >= h

            // 1. التحدب ثلاثي الأبعاد والضوء الحجمي الناعم (Soft 3D Convex Volume Gradient)
            val convexVolumeBrush = Brush.verticalGradient(
                0.0f to (if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.24f)),
                0.32f to (if (isDark) themeColor.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.08f)),
                0.75f to Color.Transparent,
                1.0f to (if (isDark) themeColor.copy(alpha = 0.12f) else themeColor.copy(alpha = 0.14f))
            )

            // 2. القوسان الجانبيان وحواف الكبسولة الناعمة (Cap Specular Highlights)
            val cap1Brush = if (isHorizontal) {
                Brush.radialGradient(
                    colors = listOf(
                        (if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.18f)),
                        Color.Transparent
                    ),
                    center = Offset(h * 0.5f, h * 0.5f),
                    radius = h * 0.85f
                )
            } else {
                Brush.radialGradient(
                    colors = listOf(
                        (if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.18f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, w * 0.5f),
                    radius = w * 0.85f
                )
            }

            val cap2Brush = if (isHorizontal) {
                Brush.radialGradient(
                    colors = listOf(
                        (if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.16f)),
                        Color.Transparent
                    ),
                    center = Offset(w - h * 0.5f, h * 0.5f),
                    radius = h * 0.85f
                )
            } else {
                Brush.radialGradient(
                    colors = listOf(
                        (if (isDark) themeColor.copy(alpha = 0.12f) else themeColor.copy(alpha = 0.16f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h - w * 0.5f),
                    radius = w * 0.85f
                )
            }

            // 3. النسيج الحبيبي الملحي الناعم المنتشر على جسم الكبسولة (Stippled Frosted Salt Texture)
            val grainCount = 140
            var seed = 42L
            fun nextFloat(): Float {
                seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
                return (seed.toFloat() / 0xFFFFFFFFL.toFloat()).coerceIn(0f, 1f)
            }

            val grainPoints = ArrayList<Triple<Offset, Float, Color>>(grainCount)
            for (i in 0 until grainCount) {
                val rx = nextFloat()
                val ry = nextFloat()
                val px = 6f + rx * (w - 12f)
                val py = 5f + ry * (h - 10f)

                val inBounds = if (isHorizontal) {
                    val centerY = h / 2f
                    val leftCenter = Offset(radiusPx, centerY)
                    val rightCenter = Offset(w - radiusPx, centerY)
                    when {
                        px < radiusPx -> (px - leftCenter.x) * (px - leftCenter.x) + (py - leftCenter.y) * (py - leftCenter.y) <= radiusPx * radiusPx
                        px > w - radiusPx -> (px - rightCenter.x) * (px - rightCenter.x) + (py - rightCenter.y) * (py - rightCenter.y) <= radiusPx * radiusPx
                        else -> py in 2f..(h - 2f)
                    }
                } else {
                    val centerX = w / 2f
                    val topCenter = Offset(centerX, radiusPx)
                    val bottomCenter = Offset(centerX, h - radiusPx)
                    when {
                        py < radiusPx -> (px - topCenter.x) * (px - topCenter.x) + (py - topCenter.y) * (py - topCenter.y) <= radiusPx * radiusPx
                        py > h - radiusPx -> (px - bottomCenter.x) * (px - bottomCenter.x) + (py - bottomCenter.y) * (py - bottomCenter.y) <= radiusPx * radiusPx
                        else -> px in 2f..(w - 2f)
                    }
                }

                if (inBounds) {
                    val dotRadius = 0.65f + nextFloat() * 0.75f
                    val isLight = nextFloat() > 0.40f
                    val alphaGrain = if (isLight) {
                        (if (isDark) 0.24f else 0.32f) + nextFloat() * 0.12f
                    } else {
                        (if (isDark) 0.18f else 0.24f) + nextFloat() * 0.10f
                    }
                    val col = if (isLight) Color.White.copy(alpha = alphaGrain) else themeColor.copy(alpha = alphaGrain)
                    grainPoints.add(Triple(Offset(px, py), dotRadius, col))
                }
            }

            // 4. إطار زجاجي دقيق جداً (Micro Frost Border) لتعريف حافة الكبسولة بدون أي ظلال خارجية
            val borderSheen = Brush.verticalGradient(
                0.0f to (if (isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.35f)),
                0.55f to (if (isDark) themeColor.copy(alpha = 0.10f) else themeColor.copy(alpha = 0.14f)),
                1.0f to (if (isDark) themeColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.22f))
            )

            onDrawWithContent {
                // 1. رسم التحدب الحجمي للكبسولة
                drawRoundRect(
                    brush = convexVolumeBrush,
                    size = size,
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
                // 2. إبراز قوسي الكبسولة
                drawRoundRect(
                    brush = cap1Brush,
                    size = size,
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
                drawRoundRect(
                    brush = cap2Brush,
                    size = size,
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
                // 3. رسم النسيج الحبيبي الملحي العضوي على السطح
                for (grain in grainPoints) {
                    drawCircle(
                        color = grain.third,
                        radius = grain.second,
                        center = grain.first
                    )
                }
                // 4. رسم الإطار الزجاجي فائق الرقة
                drawRoundRect(
                    brush = borderSheen,
                    size = size,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 0.8f)
                )

                // 5. رسم محتوى الشريط (الأيقونات ومؤشر الاختيار) بنقاء تام
                drawContent()
            }
        }
}

/**
 * 3D Matrix4-style liquid spring entrance modifier (GPU Draw-phase only).
 * Animates perspective tilt (rotationX), scale, vertical glide, and alpha simultaneously.
 */
@Composable
fun Modifier.liquid3DEntrance(key: Any? = Unit): Modifier {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.70f,
                stiffness = 220f
            )
        )
    }
    return this.graphicsLayer {
        val p = progress.value
        val inv = 1f - p
        cameraDistance = 14f * density
        rotationX = inv * 18f
        scaleX = 0.88f + 0.12f * p
        scaleY = 0.88f + 0.12f * p
        translationY = inv * 28f
        alpha = p.coerceIn(0f, 1f)
    }
}


