package com.ozdemir.konusbakalim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.nextInTopic
import com.ozdemir.konusbakalim.data.lessonNumber
import com.ozdemir.konusbakalim.data.topicOf
import com.ozdemir.konusbakalim.data.Lesson
import com.ozdemir.konusbakalim.speech.Speaker
import kotlinx.coroutines.delay

/** Ders sonu ekranı: puan ve yıldızlar. */
@Composable
fun ResultScreen(
    lesson: Lesson,
    score: Int,
    speaker: Speaker,
    onHome: () -> Unit,
    onNext: (Int) -> Unit
) {
    val stars = when {
        score >= 85 -> 3
        score >= 65 -> 2
        else -> 1
    }
    val (titleEn, msgTr) = when (stars) {
        3 -> "Excellent!" to "Mükemmel! Telaffuzun çok iyi, böyle devam!"
        2 -> "Well done!" to "Çok iyi! Biraz daha pratikle mükemmel olacak."
        else -> "Good start!" to "İyi bir başlangıç! Dersi tekrar ederek puanını yükseltebilirsin."
    }
    val next = nextInTopic(lesson)

    LaunchedEffect(Unit) {
        delay(300)
        speaker.speak(titleEn, false)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Leo(modifier = Modifier.fillMaxWidth(0.5f), talking = speaker.speaking, happy = true)

        Text("Tebrikler!", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
        Text(
            "${topicOf(lesson.topic).title} · Ders ${lessonNumber(lesson)} · ${lesson.title} tamamlandı",
            fontSize = 15.sp,
            color = K.Muted,
            textAlign = TextAlign.Center
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { i ->
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (i < stars) K.Orange else K.Line,
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(K.Card)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Telaffuz puanın", fontSize = 14.sp, color = K.Muted, fontWeight = FontWeight.SemiBold)
            Text("%$score", fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = K.Blue)
            Text(
                "$stars yıldız kazandın",
                fontSize = 14.sp,
                color = K.Muted
            )
        }

        Bubble(main = titleEn, sub = msgTr, modifier = Modifier.fillMaxWidth())

        if (next != null) {
            PrimaryButton(
                text = "Sıradaki ders: ${next.title}",
                onClick = { onNext(next.id) },
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight
            )
        }
        OutlineButton(
            text = "Ana sayfaya dön",
            onClick = onHome,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
