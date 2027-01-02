package com.ozdemir.konusbakalim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.Lesson
import com.ozdemir.konusbakalim.data.lessonNumber
import com.ozdemir.konusbakalim.data.topicOf
import com.ozdemir.konusbakalim.speech.Listener
import com.ozdemir.konusbakalim.speech.Scoring
import com.ozdemir.konusbakalim.speech.Speaker
import kotlinx.coroutines.delay

/** 1. bölüm: kalıpları tek tek öğren, dinle ve tekrar et. */
@Composable
fun LearnScreen(
    lesson: Lesson,
    speaker: Speaker,
    listener: Listener,
    withMic: (() -> Unit) -> Unit,
    onClose: () -> Unit,
    onDone: (List<Int>) -> Unit,
    slow: Boolean = false
) {
    var index by remember { mutableIntStateOf(0) }
    val scores = remember { mutableStateListOf<Int>().apply { repeat(lesson.phrases.size) { add(-1) } } }
    var result by remember { mutableStateOf<Scoring.Result?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val phrase = lesson.phrases[index]
    val totalSteps = lesson.phrases.size + lesson.turns.size

    LaunchedEffect(index) {
        result = null
        error = null
        speaker.teacherFemale = com.ozdemir.konusbakalim.avatar.Teachers.current.female
        delay(400)
        speaker.speak(phrase.en, slow)
    }
    DisposableEffect(Unit) {
        onDispose { listener.cancel() }
    }

    val onMic: () -> Unit = {
        if (listener.listening) {
            listener.finish()
        } else {
            withMic {
                speaker.stop()
                error = null
                listener.start(
                    onText = { alts ->
                        val r = Scoring.check(phrase.en, alts)
                        result = r
                        if (r.score > scores[index]) scores[index] = r.score
                    },
                    onFail = { msg -> error = msg }
                )
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Üst çubuk
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(
                icon = Icons.Filled.Close,
                description = "Dersi kapat",
                onClick = onClose,
                bordered = false
            )
            Spacer(Modifier.width(12.dp))
            ProgressLine(
                fraction = (index + 1).toFloat() / totalSteps,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Text("${index + 1}/$totalSteps", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = K.Muted)
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${topicOf(lesson.topic).title.uppercase(java.util.Locale.forLanguageTag("tr"))} · DERS ${lessonNumber(lesson)} · ${lesson.title.uppercase(java.util.Locale.forLanguageTag("tr"))}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = K.Muted,
                    letterSpacing = 0.6.sp
                )
                Text("Yeni kalıp öğren", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
            }

            // Leo ve konuşma balonu
            Row(verticalAlignment = Alignment.Bottom) {
                Leo(modifier = Modifier.weight(0.2f), talking = speaker.speaking)
                Spacer(Modifier.width(10.dp))
                Bubble(
                    main = if (index == 0) lesson.intro else "Şimdi sen söyle! Mikrofona dokun, ben dinliyorum.",
                    modifier = Modifier
                        .weight(0.8f)
                        .padding(bottom = 6.dp)
                )
            }

            // Kalıp kartı
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(K.Card)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Pill("Yeni kalıp")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        phrase.en,
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = K.Ink
                    )
                    Text(phrase.tr, fontSize = 16.sp, lineHeight = 22.sp, color = K.Muted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineButton(
                        text = "Dinle",
                        onClick = { speaker.speak(phrase.en, false) },
                        modifier = Modifier.weight(1f),
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        filled = true
                    )
                    OutlineButton(
                        text = "Yavaş dinle",
                        onClick = { speaker.speak(phrase.en, true) },
                        modifier = Modifier.weight(1f),
                        icon = Icons.AutoMirrored.Filled.VolumeDown
                    )
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(K.Line)
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Parça parça", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = K.Muted)
                    phrase.parts.forEach { part ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Pill(part.en, bg = K.BlueSoft, fg = K.BlueDark)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                part.tr,
                                fontSize = 14.sp,
                                color = K.Muted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Sonuç
                val r = result
                if (listener.listening) {
                    Text(
                        if (listener.partial.isBlank()) "Dinliyorum… konuşabilirsin" else listener.partial,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = K.Blue
                    )
                } else if (r != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScoreChip(r.score)
                        MarkedText(r.marks)
                        Text("Duyduğum: \"${r.heard}\"", fontSize = 13.sp, color = K.Muted)
                    }
                }
                val e = error
                if (e != null && !listener.listening) {
                    Text(e, fontSize = 14.sp, color = K.TipIcon, fontWeight = FontWeight.SemiBold)
                }
            }

            val tip = phrase.tip
            if (tip != null) {
                TipCard(title = "Telaffuz ipucu:", body = tip)
            }
        }

        // Alt düğmeler
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MicButton(
                listening = listener.listening,
                onClick = onMic,
                modifier = Modifier
                    .weight(0.2f)
                    .aspectRatio(1f)
            )
            PrimaryButton(
                text = if (index < lesson.phrases.lastIndex) "Devam" else "Devam · ${com.ozdemir.konusbakalim.avatar.Teachers.current.name} ile dene",
                onClick = {
                    listener.cancel()
                    speaker.stop()
                    if (index < lesson.phrases.lastIndex) {
                        index++
                    } else {
                        onDone(scores.toList())
                    }
                },
                modifier = Modifier.weight(0.8f),
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight
            )
        }
    }
}
