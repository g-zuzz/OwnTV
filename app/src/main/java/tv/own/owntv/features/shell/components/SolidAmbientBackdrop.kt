package tv.own.owntv.features.shell.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import tv.own.owntv.ui.theme.LocalGlass
import tv.own.owntv.ui.theme.drawRadialGlow

/**
 * Setup-wizard-style radiance for the solid shell. It is a single lightweight Canvas overlay: no
 * blur or per-card work; the glow itself is one small cached gradient image. Glass mode already gets
 * depth from its wallpaper/frost and skips this layer entirely.
 */
@Composable
fun SolidAmbientBackdrop(
    glowEnabled: Boolean,
    pulseEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlass.current
    if (!glowEnabled || glass.enabled || tv.own.owntv.ui.theme.LocalStagePalette.current.isLight) return

    val primary = tv.own.owntv.ui.theme.stageAccent.accent
    // Where the ring is in its swell, eased: 0 = smallest and faintest, 1 = largest and fullest. It is
    // stepped like OwnTVSpinner rather than animated every frame: this Canvas covers the whole screen,
    // so each change redraws the window, and per frame that kept the GPU busy for as long as the browse
    // UI showed. Only the draw phase reads it, so a step costs one redraw and no recomposition.
    val swell = remember { mutableFloatStateOf(0f) }
    if (pulseEnabled) {
        LaunchedEffect(Unit) {
            val startedAt = System.nanoTime()
            while (true) {
                swell.floatValue = pulseSwell((System.nanoTime() - startedAt) / 1_000_000L)
                kotlinx.coroutines.delay(PULSE_STEP_MS)
            }
        }
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.54f, size.height * 0.45f)
        val glowRadius = size.minDimension * 0.46f
        // A cached gradient image, not a brush: a screen-sized gradient is the costliest draw on
        // low-end TV GPUs, and the pulse below redraws this on every step (see GradientTextures.kt).
        drawRadialGlow(
            colors = listOf(
                primary.copy(alpha = 0.14f),
                primary.copy(alpha = 0.052f),
                Color.Transparent,
            ),
            center = center,
            radius = glowRadius,
        )
        if (pulseEnabled) {
            val swellNow = swell.floatValue
            val presence = 0.38f + (1f - 0.38f) * swellNow
            val scale = 0.92f + (1.06f - 0.92f) * swellNow
            drawCircle(
                color = primary.copy(alpha = 0.20f * presence),
                radius = size.minDimension * 0.34f * scale,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

/** One way of the swell; it then runs back the same way, as the reversing animation it replaces did. */
private const val PULSE_HALF_MS = 6_000L

/** Ten redraws a second instead of the display's 60; the ring moves a pixel or two per step. */
private const val PULSE_STEP_MS = 100L

/** The eased swell [elapsedMs] into the pulse: 0 → 1 over [PULSE_HALF_MS], then back to 0. */
internal fun pulseSwell(elapsedMs: Long): Float {
    val t = (elapsedMs % (PULSE_HALF_MS * 2)).toFloat() / PULSE_HALF_MS
    return FastOutSlowInEasing.transform(if (t <= 1f) t else 2f - t)
}
