package com.ozdemir.konusbakalim.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ozdemir.konusbakalim.avatar.Teachers

/**
 * Seçili konuşma arkadaşının yuvarlak fotoğrafı (eski çizgi karakter Leo'nun yerine).
 * Konuşurken çevresinde yumuşak bir halka büyüyüp küçülür.
 */
@Composable
fun Leo(
    modifier: Modifier = Modifier,
    talking: Boolean = false,
    happy: Boolean = false
) {
    val t = Teachers.current
    val inf = rememberInfiniteTransition(label = "halka")
    val pulse by inf.animateFloat(0.3f, 1f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "nabiz")
    Box(
        modifier
            .aspectRatio(1f)
            .drawBehind {
                if (talking || happy) {
                    drawCircle(K.Orange.copy(alpha = if (talking) 0.25f + 0.45f * pulse else 0.6f), radius = size.minDimension / 2)
                }
            }
            .padding(4.dp)
            .clip(CircleShape)
            .background(K.BlueSoft)
    ) {
        Image(
            painterResource(t.photo),
            contentDescription = if (talking) "${t.name} konuşuyor" else t.name,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, -0.72f),
            modifier = Modifier.fillMaxSize()
        )
    }
}
