package com.nikhil.bob.app

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** One retro-future look for the app, the popup and the bubble: night sky, neon, cut corners. */
object Neon {
    val Night = Color(0xFF07021A)
    val Panel = Color(0xE6140A2E)
    val Cyan = Color(0xFF2DF9FF)
    val Pink = Color(0xFFFF3DAE)
    val Purple = Color(0xFF8A4DFF)
    val Sun = Color(0xFFFFC857)
    val Ink = Color(0xFFF4ECFF)
    val Dim = Color(0xFFB7A6E0)
    val Danger = Color(0xFFFF6B7A)

    val cut = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp)
    val smallCut = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)

    val colors = darkColorScheme(
        primary = Cyan, onPrimary = Night, secondary = Pink, onSecondary = Night, background = Night, onBackground = Ink,
        surface = Color(0xFF140A2E), onSurface = Ink, surfaceVariant = Color(0xFF22124A), onSurfaceVariant = Dim,
        outline = Purple, error = Danger,
    )

    val type: Typography = Typography().let { t ->
        fun TextStyle.mono() = copy(fontFamily = FontFamily.Monospace)
        t.copy(
            headlineMedium = t.headlineMedium.mono(), titleLarge = t.titleLarge.mono(), titleMedium = t.titleMedium.mono(),
            bodyLarge = t.bodyLarge.mono(), bodyMedium = t.bodyMedium.mono(), bodySmall = t.bodySmall.mono(),
            labelLarge = t.labelLarge.mono(), labelMedium = t.labelMedium.mono(), labelSmall = t.labelSmall.mono(),
        )
    }

    fun glow(color: Color) = Shadow(color, Offset.Zero, 24f)
}

/**
 * Night sky, striped sunset and a perspective grid. The grid scrolls only while BOB is busy,
 * so an idle screen costs no battery.
 */
@Composable
fun RetroBackground(busy: Boolean, modifier: Modifier = Modifier) {
    val still = remember { mutableFloatStateOf(0f) }
    val moving: State<Float> = if (busy) {
        rememberInfiniteTransition(label = "grid")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "scroll")
    } else {
        still
    }
    ComposeCanvas(modifier) {
        val horizon = size.height * 0.68f
        drawRect(Brush.verticalGradient(listOf(Neon.Night, Color(0xFF1B0840), Color(0xFF4A0F5C)), endY = horizon))
        // Stars at fixed pseudo-random places.
        for (i in 0 until 60) {
            val at = Offset((i * 137.5f) % size.width, (i * i * 53f) % (horizon * 0.7f))
            drawCircle(Neon.Ink.copy(alpha = 0.15f + (i % 5) * 0.08f), 1.5f + i % 3, at)
        }
        val radius = size.width * 0.27f
        val center = Offset(size.width / 2, horizon - radius * 0.25f)
        clipRect(bottom = horizon) {
            drawCircle(Brush.verticalGradient(listOf(Neon.Sun, Neon.Pink), center.y - radius, horizon), radius, center, alpha = 0.55f)
            var y = center.y - radius * 0.2f
            var gap = 3f
            while (y < horizon) {
                drawRect(Color(0xFF3A0C50), Offset(center.x - radius, y), Size(radius * 2, gap))
                y += gap + 16f
                gap += 2f
            }
        }
        drawRect(Color(0xFF0B0222), Offset(0f, horizon), Size(size.width, size.height - horizon))
        drawLine(Neon.Pink, Offset(0f, horizon), Offset(size.width, horizon), 3f)
        val depth = size.height - horizon
        for (i in 0 until 12) {
            val p = (i + moving.value) / 12f
            val y = horizon + depth * p * p
            drawLine(Neon.Purple.copy(alpha = 0.25f + 0.45f * p), Offset(0f, y), Offset(size.width, y), 2f)
        }
        for (i in -8..8) {
            drawLine(
                Neon.Purple.copy(alpha = 0.5f), Offset(size.width / 2 + i * size.width * 0.04f, horizon),
                Offset(size.width / 2 + i * size.width * 0.28f, size.height), 2f,
            )
        }
        // Scanlines, and a veil so text stays readable.
        var line = 0f
        while (line < size.height) {
            drawRect(Color.Black.copy(alpha = 0.18f), Offset(0f, line), Size(size.width, 2f))
            line += 7f
        }
        drawRect(Neon.Night.copy(alpha = 0.35f))
    }
}

/** The same cut-corner neon panel for the plain views of the popup and bubble. */
class CutDrawable(
    private val top: Int,
    private val bottom: Int,
    private val edge: Int,
    private val cut: Float,
    private val stroke: Float,
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = edge
        strokeWidth = stroke
    }
    private val path = Path()

    override fun onBoundsChange(bounds: Rect) {
        val l = bounds.left + stroke / 2
        val t = bounds.top + stroke / 2
        val r = bounds.right - stroke / 2
        val b = bounds.bottom - stroke / 2
        path.reset()
        path.moveTo(l + cut, t)
        path.lineTo(r, t)
        path.lineTo(r, b - cut)
        path.lineTo(r - cut, b)
        path.lineTo(l, b)
        path.lineTo(l, t + cut)
        path.close()
        fill.shader = LinearGradient(l, t, l, b, top, bottom, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        canvas.drawPath(path, fill)
        canvas.drawPath(path, line)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Required by the platform class")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
