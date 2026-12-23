package com.japapp.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.japapp.model.ConnectionUiState
import com.japapp.model.Language
import com.japapp.model.ServiceStatus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun JapanFlag(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val corner = CornerRadius(size.height * 0.16f, size.height * 0.16f)
        val clip = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner))
        }
        clipPath(clip) {
            drawRect(Color.White)
            drawCircle(
                color = Color(0xFFBC002D),
                radius = size.height * 0.29f,
                center = center,
            )
        }
    }
}

@Composable
fun UkFlag(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(h * 0.16f, h * 0.16f)
        val clip = Path().apply {
            addRoundRect(RoundRect(0f, 0f, w, h, corner))
        }
        clipPath(clip) {
            drawRect(Color(0xFF012169))
            // White saltire
            drawLine(Color.White, Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.24f, cap = StrokeCap.Square)
            drawLine(Color.White, Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.24f, cap = StrokeCap.Square)
            // Red saltire
            drawLine(Color(0xFFC8102E), Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.08f, cap = StrokeCap.Square)
            drawLine(Color(0xFFC8102E), Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.08f, cap = StrokeCap.Square)
            // White cross
            drawRect(Color.White, topLeft = Offset(w / 2f - h * 0.17f, 0f), size = Size(h * 0.34f, h))
            drawRect(Color.White, topLeft = Offset(0f, h / 2f - h * 0.17f), size = Size(w, h * 0.34f))
            // Red cross
            drawRect(Color(0xFFC8102E), topLeft = Offset(w / 2f - h * 0.10f, 0f), size = Size(h * 0.20f, h))
            drawRect(Color(0xFFC8102E), topLeft = Offset(0f, h / 2f - h * 0.10f), size = Size(w, h * 0.20f))
        }
    }
}

@Composable
fun LanguageFlag(language: Language, modifier: Modifier = Modifier) {
    if (language == Language.JAPANESE) JapanFlag(modifier) else UkFlag(modifier)
}

@Composable
fun Waveform(
    level: Float,
    color: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 7,
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val smoothedLevel by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = tween(120),
        label = "level",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val gap = w / (barCount * 2.4f)
        val barWidth = (w - gap * (barCount + 1)) / barCount
        for (i in 0 until barCount) {
            val wave = (sin(phase + i * 0.85f) * 0.5f + 0.5f)
            val centerFactor = 1f - abs(i - (barCount - 1) / 2f) / barCount
            val amplitude = smoothedLevel.coerceAtLeast(0.12f) * (0.55f + 0.45f * centerFactor) * wave
            val barHeight = (h * (0.14f + 0.86f * amplitude)).coerceIn(h * 0.14f, h)
            val x = gap + i * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, (h - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun ThinkingDots(
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 9.dp,
    spacing: Dp = 7.dp,
) {
    val transition = rememberInfiniteTransition(label = "thinking")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 620, delayMillis = index * 170, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot$index",
            )
            Box(
                Modifier
                    .size(dotSize)
                    .background(color.copy(alpha = alpha), CircleShape)
            )
        }
    }
}

@Composable
fun ReadyMicPulse(
    tint: Color,
    container: Color,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
) {
    val transition = rememberInfiniteTransition(label = "readyPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )
    Box(modifier.size(size * 1.6f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val baseRadius = size.toPx() / 2f
            val maxRadius = this.size.minDimension / 2f
            val secondPhase = (pulse + 0.5f) % 1f
            drawCircle(
                color = tint.copy(alpha = (1f - pulse) * 0.32f),
                radius = baseRadius + (maxRadius - baseRadius) * pulse,
                center = center,
                style = Stroke(width = 1.8.dp.toPx()),
            )
            drawCircle(
                color = tint.copy(alpha = (1f - secondPhase) * 0.22f),
                radius = baseRadius + (maxRadius - baseRadius) * secondPhase,
                center = center,
                style = Stroke(width = 1.8.dp.toPx()),
            )
        }
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.44f),
            )
        }
    }
}

@Composable
fun GlassCard(
    background: Color,
    border: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, border, shape),
        content = content,
    )
}

@Composable
fun GlassPillButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x2BFFFFFF))
            .border(1.dp, Color(0x45FFFFFF), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun ConnectionPill(
    connection: ConnectionUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (dotColor, text) = when {
        !connection.networkAvailable -> Color(0xFFFF6B6B) to "No internet · waiting to reconnect"
        connection.serviceStatus == ServiceStatus.NOT_CONFIGURED -> Color(0xFFFBBF24) to "Online · API key not configured"
        connection.serviceStatus == ServiceStatus.INVALID_KEY -> Color(0xFFFF6B6B) to "Online · API key rejected"
        connection.serviceStatus == ServiceStatus.CHECKING -> Color(0xFFFBBF24) to "Online · checking translation service..."
        connection.serviceStatus == ServiceStatus.CONNECTED -> {
            Color(0xFF34D399) to "Online · Translation ready"
        }
        connection.serviceStatus == ServiceStatus.OFFLINE -> Color(0xFFFF6B6B) to "Online · translation service offline"
        else -> Color(0xFFFF6B6B) to "Online · translation service unavailable"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x66000000))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(9.dp).background(dotColor, CircleShape))
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (connection.networkAvailable) Icons.Default.Wifi else Icons.Default.WifiOff,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.93f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ScenicBackground(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF061226), Color(0xFF16345E), Color(0xFF466691)),
                startY = 0f,
                endY = h * 0.8f,
            ),
            size = size,
        )
        // Soft moon glow (kept clear of the headline)
        val glowCenter = Offset(w * 0.88f, h * 0.09f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4DDCEBFF), Color.Transparent),
                center = glowCenter,
                radius = w * 0.34f,
            ),
            radius = w * 0.34f,
            center = glowCenter,
        )
        drawCircle(color = Color(0xFFEAF2FF).copy(alpha = 0.85f), radius = w * 0.030f, center = Offset(w * 0.885f, h * 0.082f))

        // Far ridge
        val ridge = Path().apply {
            moveTo(0f, h * 0.645f)
            cubicTo(w * 0.14f, h * 0.58f, w * 0.26f, h * 0.61f, w * 0.37f, h * 0.575f)
            cubicTo(w * 0.50f, h * 0.535f, w * 0.63f, h * 0.62f, w * 0.76f, h * 0.595f)
            cubicTo(w * 0.86f, h * 0.575f, w * 0.94f, h * 0.61f, w, h * 0.585f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(ridge, Color(0xFF102A4B).copy(alpha = 0.92f))

        // Mount Fuji
        val fuji = Path().apply {
            moveTo(w * 0.08f, h * 0.725f)
            cubicTo(w * 0.23f, h * 0.69f, w * 0.32f, h * 0.56f, w * 0.385f, h * 0.40f)
            cubicTo(w * 0.405f, h * 0.37f, w * 0.445f, h * 0.37f, w * 0.465f, h * 0.40f)
            cubicTo(w * 0.53f, h * 0.56f, w * 0.62f, h * 0.69f, w * 0.79f, h * 0.725f)
            close()
        }
        drawPath(
            path = fuji,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF2C4C77), Color(0xFF0B203B)),
                startY = h * 0.37f,
                endY = h * 0.73f,
            ),
        )
        val snow = Path().apply {
            moveTo(w * 0.358f, h * 0.465f)
            cubicTo(w * 0.372f, h * 0.445f, w * 0.38f, h * 0.42f, w * 0.385f, h * 0.40f)
            cubicTo(w * 0.405f, h * 0.37f, w * 0.445f, h * 0.37f, w * 0.465f, h * 0.40f)
            cubicTo(w * 0.472f, h * 0.42f, w * 0.484f, h * 0.445f, w * 0.498f, h * 0.468f)
            lineTo(w * 0.478f, h * 0.487f)
            lineTo(w * 0.458f, h * 0.463f)
            lineTo(w * 0.438f, h * 0.49f)
            lineTo(w * 0.416f, h * 0.462f)
            lineTo(w * 0.396f, h * 0.492f)
            lineTo(w * 0.372f, h * 0.475f)
            close()
        }
        drawPath(snow, Color(0xFFDCE8F7).copy(alpha = 0.93f))

        // Pagoda on the right
        drawPagoda(centerX = w * 0.84f, baseY = h * 0.73f, unit = w * 0.095f)

        // Foreground hill
        val hill = Path().apply {
            moveTo(0f, h * 0.735f)
            cubicTo(w * 0.3f, h * 0.685f, w * 0.6f, h * 0.755f, w, h * 0.70f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = hill,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0B1D34), Color(0xFF040C18)),
                startY = h * 0.68f,
                endY = h,
            ),
        )

        // Cherry blossom branches
        drawBlossomBranch(
            start = Offset(w * 0.02f, h * 0.715f),
            control = Offset(w * 0.17f, h * 0.64f),
            end = Offset(w * 0.31f, h * 0.685f),
            strokeWidth = w * 0.012f,
        )
        drawBlossomBranch(
            start = Offset(w * 0.11f, h * 0.70f),
            control = Offset(w * 0.14f, h * 0.66f),
            end = Offset(w * 0.20f, h * 0.625f),
            strokeWidth = w * 0.007f,
        )
        drawBlossomBranch(
            start = Offset(w * 0.98f, h * 0.70f),
            control = Offset(w * 0.88f, h * 0.645f),
            end = Offset(w * 0.76f, h * 0.675f),
            strokeWidth = w * 0.011f,
        )
        drawBlossoms(
            points = listOf(
                0.10f to 0.665f, 0.135f to 0.645f, 0.17f to 0.655f, 0.195f to 0.635f,
                0.23f to 0.66f, 0.265f to 0.675f, 0.15f to 0.68f, 0.21f to 0.68f,
                0.82f to 0.66f, 0.86f to 0.65f, 0.90f to 0.66f, 0.94f to 0.675f,
                0.78f to 0.675f, 0.88f to 0.685f,
            ),
            unit = w,
        )

        // Bottom vignette for controls
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0xCC020812), Color(0xE6020812)),
                startY = h * 0.52f,
                endY = h,
            ),
            size = size,
        )
    }
}

private fun DrawScope.drawPagoda(centerX: Float, baseY: Float, unit: Float) {
    val silhouette = Color(0xFF08182E)
    val lit = Color(0xFFFBBF24).copy(alpha = 0.82f)
    var y = baseY
    val tierHeight = unit * 0.42f
    val widths = listOf(1.05f, 0.9f, 0.76f, 0.62f)
    widths.forEachIndexed { index, widthFactor ->
        val bodyWidth = unit * widthFactor * 0.62f
        val roofWidth = unit * widthFactor
        // Body
        drawRect(
            color = silhouette,
            topLeft = Offset(centerX - bodyWidth / 2f, y - tierHeight * 0.72f),
            size = Size(bodyWidth, tierHeight * 0.72f),
        )
        // Roof with upturned eaves
        val roof = Path().apply {
            moveTo(centerX - roofWidth / 2f, y - tierHeight * 0.72f)
            quadraticBezierTo(
                centerX - roofWidth * 0.34f, y - tierHeight * 0.86f,
                centerX - roofWidth * 0.26f, y - tierHeight * 1.06f,
            )
            lineTo(centerX + roofWidth * 0.26f, y - tierHeight * 1.06f)
            quadraticBezierTo(
                centerX + roofWidth * 0.34f, y - tierHeight * 0.86f,
                centerX + roofWidth / 2f, y - tierHeight * 0.72f,
            )
            close()
        }
        drawPath(roof, silhouette)
        // Lit window
        if (index < 3) {
            drawCircle(
                color = lit,
                radius = unit * 0.045f,
                center = Offset(centerX, y - tierHeight * 0.36f),
            )
        }
        y -= tierHeight * 0.92f
    }
    // Spire
    drawLine(
        color = silhouette,
        start = Offset(centerX, y - tierHeight * 0.05f),
        end = Offset(centerX, y - tierHeight * 0.62f),
        strokeWidth = unit * 0.035f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawBlossomBranch(
    start: Offset,
    control: Offset,
    end: Offset,
    strokeWidth: Float,
) {
    val path = Path().apply {
        moveTo(start.x, start.y)
        quadraticBezierTo(control.x, control.y, end.x, end.y)
    }
    drawPath(
        path = path,
        color = Color(0xFF1A0E18).copy(alpha = 0.94f),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawBlossoms(points: List<Pair<Float, Float>>, unit: Float) {
    val palette = listOf(Color(0xFFFDA4D6), Color(0xFFF9A8D4), Color(0xFFFBCFE8), Color(0xFFF472B6))
    points.forEachIndexed { index, (px, py) ->
        val center = Offset(px * size.width, py * size.height)
        val radius = unit * (0.011f + (index % 3) * 0.0035f)
        drawCircle(color = palette[index % palette.size].copy(alpha = 0.82f), radius = radius, center = center)
        drawCircle(color = Color(0xFFFFF1F8).copy(alpha = 0.75f), radius = radius * 0.35f, center = center)
    }
}
