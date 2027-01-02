package com.ozdemir.konusbakalim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.Lesson
import com.ozdemir.konusbakalim.data.OUTRO_EN
import com.ozdemir.konusbakalim.data.OUTRO_TR
import com.ozdemir.konusbakalim.speech.Listener
import com.ozdemir.konusbakalim.speech.Scoring
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.avatar.AvatarEngine
import com.ozdemir.konusbakalim.avatar.AvatarView
import com.ozdemir.konusbakalim.avatar.Teachers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class Msg(val fromLeo: Boolean, val en: String, val tr: String?, val score: Int? = null)

private const val PASS_SCORE = 60

/** 2. bölüm: Leo ile rol yaparak konuş. */
@Composable
fun TalkScreen(
    lesson: Lesson,
    speaker: Speaker,
    listener: Listener,
    avatar: AvatarEngine,
    withMic: (() -> Unit) -> Unit,
    onClose: () -> Unit,
    onDone: (List<Int>) -> Unit
) {
    var turn by remember { mutableIntStateOf(0) }
    val msgs = remember { mutableStateListOf<Msg>() }
    val scores = remember { mutableStateListOf<Int>() }
    var attempts by remember { mutableIntStateOf(0) }
    var lastResult by remember { mutableStateOf<Scoring.Result?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var slow by remember { mutableStateOf(true) }
    var showTr by remember { mutableStateOf(true) }
    var advancing by remember { mutableStateOf(false) }
    val finished = turn >= lesson.turns.size
    val scope = rememberCoroutineScope()
    val teacher = Teachers.current
    val live = remember { avatar.isInstalled(teacher) }
    val listState = rememberLazyListState()

    LaunchedEffect(turn) {
        speaker.teacherFemale = teacher.female
        // İlk cümleden önce görüntünün açılmasını bekle
        var waited = 0
        while (turn == 0 && live && !avatar.ready && avatar.problem == null && waited < 12000) {
            delay(100)
            waited += 100
        }
        attempts = 0
        lastResult = null
        error = null
        advancing = false
        if (turn < lesson.turns.size) {
            val t = lesson.turns[turn]
            msgs.add(Msg(true, t.leoEn, t.leoTr))
            delay(350)
            speaker.speak(t.leoEn, slow)
        } else {
            msgs.add(Msg(true, OUTRO_EN, OUTRO_TR))
            delay(350)
            speaker.speak(OUTRO_EN, slow)
        }
    }
    LaunchedEffect(msgs.size) {
        if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size)
    }
    DisposableEffect(Unit) {
        // Derste de gerçek görüntü konuşsun (internetsiz çalışır)
        if (live) speaker.avatar = avatar
        onDispose {
            listener.cancel()
            speaker.avatar = null
        }
    }

    val current = if (!finished) lesson.turns[turn] else null

    val onMic: () -> Unit = {
        val t = current
        if (listener.listening) {
            listener.finish()
        } else if (t != null && !advancing) {
            withMic {
                speaker.stop()
                error = null
                listener.start(
                    onText = { alts ->
                        val r = Scoring.check(t.answer, alts)
                        lastResult = r
                        if (r.score >= PASS_SCORE) {
                            advancing = true
                            msgs.add(Msg(false, r.heard.replaceFirstChar { it.uppercase() }, null, r.score))
                            scores.add(r.score)
                            scope.launch {
                                delay(900)
                                turn++
                            }
                        } else {
                            attempts++
                        }
                    },
                    onFail = { msg -> error = msg }
                )
            }
        }
    }

    val onSkip: () -> Unit = {
        if (!advancing && current != null) {
            listener.cancel()
            advancing = true
            scores.add(lastResult?.score ?: 0)
            turn++
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
    ) {
        // Mavi üst kısım
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(K.Blue)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(
                    icon = Icons.Filled.Close,
                    description = "Kapat",
                    onClick = onClose,
                    background = K.White.copy(alpha = 0.18f),
                    tint = K.White,
                    bordered = false
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Rol yapma · ${lesson.title}",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = K.White
                    )
                    Text(lesson.role, fontSize = 13.sp, color = K.White)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarView(
                    teacher, avatar,
                    Modifier
                        .weight(0.5f)
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(0.5f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Konuşma hızı", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = K.White)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(K.White.copy(alpha = 0.16f))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SpeedOption("Yavaş", slow, Modifier.weight(1f)) { slow = true }
                        SpeedOption("Normal", !slow, Modifier.weight(1f)) { slow = false }
                    }
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Switch) { showTr = !showTr }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (showTr) K.White else K.White.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (showTr) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = K.Blue, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Türkçe altyazı", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = K.White)
                    }
                }
            }
        }

        // Sohbet
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(msgs) { _, m ->
                if (m.fromLeo) {
                    Row(Modifier.fillMaxWidth()) {
                        Bubble(
                            main = m.en,
                            sub = if (showTr) m.tr else null,
                            modifier = Modifier.fillMaxWidth(0.85f)
                        )
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        Bubble(
                            main = m.en,
                            fromLeo = false,
                            dark = true,
                            modifier = Modifier.fillMaxWidth(0.8f)
                        )
                        if (m.score != null) {
                            Spacer(Modifier.size(6.dp))
                            ScoreChip(m.score)
                        }
                    }
                }
            }
            item {
                if (current != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TipCard(title = "Sıra sende!", body = "${current.hintTr} \"${current.say}\"")
                        val r = lastResult
                        if (r != null && r.score < PASS_SCORE && !listener.listening) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(K.Card)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ScoreChip(r.score)
                                MarkedText(r.marks)
                                Text("Duyduğum: \"${r.heard}\"", fontSize = 13.sp, color = K.Muted)
                            }
                        }
                    }
                }
            }
        }

        // Alt kısım
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (finished) {
                PrimaryButton(
                    text = "Dersi bitir",
                    onClick = { onDone(scores.toList()) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        description = "${teacher.name}: tekrar dinle",
                        onClick = { current?.let { speaker.speak(it.leoEn, slow) } }
                    )
                    MicButton(
                        listening = listener.listening,
                        onClick = onMic,
                        modifier = Modifier
                            .fillMaxWidth(0.24f)
                            .aspectRatio(1f)
                    )
                    if (attempts >= 2) {
                        RoundIconButton(
                            icon = Icons.Filled.SkipNext,
                            description = "Bu adımı geç",
                            onClick = onSkip
                        )
                    } else {
                        Spacer(Modifier.size(52.dp))
                    }
                }
                val e = error
                Text(
                    when {
                        listener.listening && listener.partial.isNotBlank() -> listener.partial
                        listener.listening -> "Dinliyorum… konuşabilirsin"
                        e != null -> e
                        advancing -> "Süper!"
                        attempts >= 2 -> "Zorlandıysan sağdaki düğmeyle geçebilirsin."
                        lastResult != null -> "Biraz daha net söyle, tekrar dene!"
                        else -> "Mikrofona dokun ve konuş"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 22.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (listener.listening || advancing) K.Blue else if (e != null) K.TipIcon else K.Muted
                )
            }
        }
    }
}

@Composable
private fun SpeedOption(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) K.White else K.White.copy(alpha = 0f))
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) K.OnAccent else K.White
        )
    }
}
