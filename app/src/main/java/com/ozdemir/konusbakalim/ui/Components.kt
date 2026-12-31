package com.ozdemir.konusbakalim.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.speech.Scoring

/** Konuşma balonu. fromLeo = true ise sol alt köşesi sivri olur. */
@Composable
fun Bubble(
    main: String,
    sub: String? = null,
    modifier: Modifier = Modifier,
    fromLeo: Boolean = true,
    dark: Boolean = false
) {
    val shape = if (fromLeo) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)
    }
    Column(
        modifier
            .clip(shape)
            .background(if (dark) K.UserBubble else K.Card)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            main,
            fontSize = 16.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            color = if (dark) K.White else K.Ink
        )
        if (!sub.isNullOrBlank()) {
            Text(
                sub,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = if (dark) K.White.copy(alpha = 0.8f) else K.Muted
            )
        }
    }
}

/** Turuncu ana düğme. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Row(
        modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .then(if (enabled) Modifier.background(K.Accent) else Modifier.background(K.Line))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (enabled) K.OnAccent else K.Muted
        )
        if (icon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(icon, contentDescription = null, tint = K.OnAccent)
        }
    }
}

/** Kenarlıklı ikinci düğme. */
@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false
) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (filled) K.Blue else K.Card)
            .then(if (filled) Modifier else Modifier.border(2.dp, K.Border, RoundedCornerShape(14.dp)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (filled) K.White else K.Ink)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (filled) K.White else K.Ink)
    }
}

/** Yuvarlak ikon düğmesi. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = K.Card,
    tint: Color = K.Ink,
    bordered: Boolean = true
) {
    Box(
        modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(background)
            .then(if (bordered) Modifier.border(2.dp, K.Border, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint)
    }
}

/** Mikrofon düğmesi. Dinlerken nabız gibi atar. */
@Composable
fun MicButton(
    listening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "mic")
    val pulse by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        if (listening) {
            Box(
                Modifier
                    .matchParentSize()
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(K.Orange.copy(alpha = 0.25f))
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(K.Orange)
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (listening) "Dinlemeyi bitir" else "Konuş",
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (listening) "Dinlemeyi bitir" else "Mikrofon",
                tint = K.OnAccent,
                modifier = Modifier.fillMaxSize(0.45f)
            )
        }
    }
}

/** İnce ilerleme çubuğu. */
@Composable
fun ProgressLine(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = K.Blue,
    track: Color = K.Line
) {
    Box(
        modifier
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(color)
        )
    }
}

/** Turuncu ipucu kartı. */
@Composable
fun TipCard(title: String, body: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(K.TipBg)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = K.TipIcon)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(title) }
                append(" ")
                append(body)
            },
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = K.TipText
        )
    }
}

/** Telaffuz puanı etiketi. */
@Composable
fun ScoreChip(score: Int, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when {
        score >= 80 -> Triple(K.GreenSoft, K.GreenText, "Harika!")
        score >= 60 -> Triple(K.BlueSoft, K.BlueDark, "İyi!")
        else -> Triple(K.OrangeSoft, K.OrangeText, "Tekrar dene")
    }
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (score >= 60) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text("Telaffuz %$score · $label", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

/** Doğru kelimeler yeşil, eksik kelimeler turuncu. */
@Composable
fun MarkedText(marks: List<Scoring.Mark>, modifier: Modifier = Modifier) {
    Text(
        buildAnnotatedString {
            marks.forEachIndexed { i, m ->
                withStyle(
                    SpanStyle(
                        color = if (m.ok) K.Green else K.TipIcon,
                        fontWeight = FontWeight.Bold
                    )
                ) { append(m.word) }
                if (i < marks.lastIndex) append(" ")
            }
        },
        modifier = modifier,
        fontSize = 18.sp,
        lineHeight = 24.sp
    )
}

/** Küçük etiket (örn. "Yeni kalıp"). */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, bg: Color = K.OrangeSoft, fg: Color = K.OrangeText) {
    Text(
        text,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = fg
    )
}
