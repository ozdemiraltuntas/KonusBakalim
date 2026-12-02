package com.ozdemir.konusbakalim.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay

private val LeoBg = Color(0xFFDCE5FF)
private val Skin = Color(0xFFF2C7A5)
private val SkinDark = Color(0xFFE9B48F)
private val Hair = Color(0xFF3A2A20)
private val Sweater = Color(0xFFFF8A3D)
private val Cheek = Color(0x8CF59E8B)
private val MouthIn = Color(0xFF7A2E2E)
private val Eye = Color(0xFF161B2E)

/**
 * Leo karakteri. Kodla çizilir (resim dosyası yok).
 * talking = true iken ağzı açılıp kapanır, ara sıra göz kırpar, başı hafifçe sallanır.
 */
@Composable
fun Leo(
    modifier: Modifier = Modifier,
    talking: Boolean = false,
    happy: Boolean = false
) {
    val inf = rememberInfiniteTransition(label = "leo")
    val mouth by inf.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(170, easing = LinearEasing), RepeatMode.Reverse),
        label = "mouth"
    )
    val bob by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    var blink by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3200)
            blink = true
            delay(140)
            blink = false
        }
    }

    Canvas(
        modifier
            .aspectRatio(1f)
            .semantics { contentDescription = if (talking) "Leo konuşuyor" else "Leo" }
    ) {
        val s = size.minDimension / 120f
        fun o(x: Float, y: Float) = Offset(x * s, y * s)

        val circle = Path().apply { addOval(Rect(0f, 0f, 120f * s, 120f * s)) }
        clipPath(circle) {
            drawCircle(LeoBg, radius = 60f * s, center = o(60f, 60f))

            // Gövde (turuncu kazak)
            val body = Path().apply {
                moveTo(20f * s, 120f * s)
                cubicTo(24f * s, 94f * s, 44f * s, 86f * s, 60f * s, 86f * s)
                cubicTo(76f * s, 86f * s, 96f * s, 94f * s, 100f * s, 120f * s)
                close()
            }
            drawPath(body, Sweater)

            translate(left = 0f, top = -bob * 1.6f * s) {
                // Boyun
                drawRect(SkinDark, topLeft = o(52f, 72f), size = Size(16f * s, 18f * s))
                // Kulaklar
                drawCircle(SkinDark, radius = 6f * s, center = o(34f, 56f))
                drawCircle(SkinDark, radius = 6f * s, center = o(86f, 56f))
                // Yüz
                drawOval(Skin, topLeft = o(34f, 26f), size = Size(52f * s, 56f * s))
                // Saç
                val hair = Path().apply {
                    moveTo(33f * s, 50f * s)
                    cubicTo(32f * s, 28f * s, 48f * s, 20f * s, 62f * s, 21f * s)
                    cubicTo(78f * s, 22f * s, 90f * s, 32f * s, 87f * s, 50f * s)
                    cubicTo(80f * s, 40f * s, 70f * s, 36f * s, 58f * s, 37f * s)
                    cubicTo(48f * s, 38f * s, 40f * s, 42f * s, 33f * s, 50f * s)
                    close()
                }
                drawPath(hair, Hair)

                // Kaşlar
                val browLift = if (talking || happy) 1.5f else 0f
                val browL = Path().apply {
                    moveTo(45f * s, (48f - browLift) * s)
                    quadraticBezierTo(50f * s, (44f - browLift) * s, 55f * s, (47f - browLift) * s)
                }
                val browR = Path().apply {
                    moveTo(65f * s, (47f - browLift) * s)
                    quadraticBezierTo(70f * s, (44f - browLift) * s, 75f * s, (48f - browLift) * s)
                }
                val browStroke = Stroke(width = 2.5f * s, cap = StrokeCap.Round)
                drawPath(browL, Hair, style = browStroke)
                drawPath(browR, Hair, style = browStroke)

                // Gözler
                if (blink) {
                    drawLine(Eye, o(47f, 56f), o(53f, 56f), strokeWidth = 2.5f * s, cap = StrokeCap.Round)
                    drawLine(Eye, o(67f, 56f), o(73f, 56f), strokeWidth = 2.5f * s, cap = StrokeCap.Round)
                } else {
                    drawCircle(Eye, radius = 3.2f * s, center = o(50f, 56f))
                    drawCircle(Eye, radius = 3.2f * s, center = o(70f, 56f))
                    drawCircle(Color.White, radius = 1f * s, center = o(51f, 55f))
                    drawCircle(Color.White, radius = 1f * s, center = o(71f, 55f))
                }

                // Yanaklar
                drawCircle(Cheek, radius = 4f * s, center = o(45f, 64f))
                drawCircle(Cheek, radius = 4f * s, center = o(75f, 64f))

                // Ağız
                if (talking) {
                    val ry = 1.5f + 3.8f * mouth
                    drawOval(MouthIn, topLeft = o(54f, 69f - ry), size = Size(12f * s, 2f * ry * s))
                } else {
                    val smile = Path().apply {
                        moveTo(51f * s, 67f * s)
                        quadraticBezierTo(60f * s, (if (happy) 78f else 75f) * s, 69f * s, 67f * s)
                    }
                    drawPath(smile, Eye, style = Stroke(width = 3f * s, cap = StrokeCap.Round))
                }
            }
        }
    }
}
