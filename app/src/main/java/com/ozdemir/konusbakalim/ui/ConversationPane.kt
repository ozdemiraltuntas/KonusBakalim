package com.ozdemir.konusbakalim.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.ozdemir.konusbakalim.speech.WhisperPack
import com.ozdemir.konusbakalim.speech.VoiceKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ozdemir.konusbakalim.data.Lang
import com.ozdemir.konusbakalim.speech.Listener
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.translate.OfflineTranslator

private data class ConvMsg(val fromLeft: Boolean, val original: String, val translated: String)

/**
 * Konuşma bölümü: iki kişi sırayla kendi dilinde konuşur ya da yazar.
 * Telefon çevirir, ekrana yazar ve karşı tarafın dilinde sesli okur.
 */
@Composable
fun ConversationPane(
    left: Lang,
    right: Lang,
    translator: OfflineTranslator,
    speaker: Speaker,
    listener: Listener,
    withMic: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val msgs = remember { mutableStateListOf<ConvMsg>() }
    var typing by remember { mutableStateOf("") }
    var typeLeft by remember { mutableStateOf(true) }
    var activeLeft by remember { mutableStateOf<Boolean?>(null) } // hangi taraf dinleniyor
    var big by remember { mutableStateOf<ConvMsg?>(null) }
    val listState = rememberLazyListState()
    val ready = translator.isReady(left.code) && translator.isReady(right.code)
    val scope = rememberCoroutineScope()

    // Otomatik karşılıklı konuşma (basmadan)
    var auto by remember { mutableStateOf(false) }
    var lastLeft by remember { mutableStateOf<Boolean?>(null) }
    var askDownload by remember { mutableStateOf(false) }
    var autoRun by remember { mutableStateOf(0) } // her artışta yeniden dinle

    DisposableEffect(Unit) {
        onDispose {
            auto = false
            listener.cancel()
        }
    }

    LaunchedEffect(msgs.size) {
        if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1)
    }

    fun add(text: String, fromLeft: Boolean, voice: VoiceKind? = null, after: (() -> Unit)? = null) {
        if (text.isBlank()) {
            after?.invoke()
            return
        }
        if (!ready) {
            Toast.makeText(context, "Önce dil paketlerini indir.", Toast.LENGTH_SHORT).show()
            auto = false
            return
        }
        val from = if (fromLeft) left else right
        val to = if (fromLeft) right else left
        translator.translate(
            text, from.code, to.code,
            onResult = { r ->
                msgs.add(ConvMsg(fromLeft, text, r))
                val spoke = speaker.speak(r, false, to.locale, voice)
                if (!spoke) {
                    Toast.makeText(context, "${to.name} için ses paketi yok, sadece yazı gösteriliyor.", Toast.LENGTH_SHORT).show()
                }
                if (after != null) {
                    // Okuma bitince devam et (telefonun kendi sesini dinlemesin)
                    scope.launch {
                        if (spoke) {
                            var w = 0
                            while (!speaker.speaking && w < 1500) { delay(100); w += 100 }
                            while (speaker.speaking) delay(150)
                        }
                        delay(400)
                        after()
                    }
                }
            },
            onError = { e ->
                Toast.makeText(context, e, Toast.LENGTH_SHORT).show()
                after?.invoke()
            }
        )
    }

    // Otomatik mod döngüsü: dinle -> dili anla -> çevir -> oku -> tekrar dinle
    LaunchedEffect(auto, autoRun) {
        if (!auto) return@LaunchedEffect
        speaker.stop()
        listener.startAuto(
            first = left.code,
            second = right.code,
            lastWasFirst = lastLeft,
            onText = { text, isLeft ->
                lastLeft = isLeft
                add(text, isLeft, listener.lastVoice) { if (auto) autoRun++ }
            },
            onQuiet = { if (auto) autoRun++ },
            onFail = { e ->
                auto = false
                Toast.makeText(context, e, Toast.LENGTH_LONG).show()
            }
        )
    }

    fun toggleAuto() {
        if (auto) {
            auto = false
            listener.cancel()
            return
        }
        if (!WhisperPack.installed) {
            askDownload = true
            return
        }
        withMic {
            activeLeft = null
            lastLeft = null
            auto = true
            autoRun++
        }
    }

    fun listen(fromLeft: Boolean) {
        if (auto) {
            auto = false
            listener.cancel()
        }
        if (listener.listening) {
            listener.finish()
            return
        }
        withMic {
            speaker.stop()
            activeLeft = fromLeft
            val lang = if (fromLeft) left else right
            listener.start(
                onText = { alts ->
                    activeLeft = null
                    add(alts.first(), fromLeft, listener.lastVoice)
                },
                onFail = { e ->
                    activeLeft = null
                    Toast.makeText(context, e, Toast.LENGTH_LONG).show()
                },
                language = lang.tag
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Mesajlar
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (msgs.isEmpty()) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(K.Card)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Nasıl kullanılır?", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
                        Text(
                            "1. Sen ${left.name} mikrofonuna basıp konuş.\n" +
                                "2. Telefon ${right.name} olarak sesli söyler.\n" +
                                "3. Karşındaki ${right.name} mikrofonuna basıp cevap verir.\n" +
                                "4. Telefon sana ${left.name} okur.\n\n" +
                                "Ortadaki OTO düğmesine basarsan basmadan konuşursunuz: telefon kimin hangi dilde konuştuğunu kendisi anlar, çevirir, okur ve tekrar dinler.\n\n" +
                                "Bir mesaja dokunursan çeviri tam ekran büyük yazıyla açılır, karşındakine gösterebilirsin.",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = K.Muted
                        )
                    }
                }
            }
            itemsIndexed(msgs) { _, m ->
                val fromLang = if (m.fromLeft) left else right
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = if (m.fromLeft) Alignment.Start else Alignment.End
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth(0.85f)
                            .clip(
                                RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (m.fromLeft) 4.dp else 18.dp,
                                    bottomEnd = if (m.fromLeft) 18.dp else 4.dp
                                )
                            )
                            .background(if (m.fromLeft) K.Card else K.BlueSoft)
                            .clickable(role = Role.Button, onClickLabel = "Büyük göster") { big = m }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "${fromLang.name}: ${m.original}",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = K.Muted
                        )
                        Text(m.translated, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = K.Ink)
                    }
                }
            }
        }

        // Yazarak gönder
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (typeLeft) left.name else right.name,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (typeLeft) K.Card else K.BlueSoft)
                    .clickable(role = Role.Button, onClickLabel = "Yazma dilini değiştir") { typeLeft = !typeLeft }
                    .padding(horizontal = 10.dp, vertical = 14.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = K.Ink
            )
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = typing,
                onValueChange = { typing = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Yaz…") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = K.Blue,
                    unfocusedBorderColor = K.Line,
                    focusedContainerColor = K.Card,
                    unfocusedContainerColor = K.Card
                )
            )
            IconButton(
                onClick = {
                    add(typing.trim(), typeLeft)
                    typing = ""
                },
                enabled = typing.isNotBlank()
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder", tint = K.Blue)
            }
            IconButton(onClick = { msgs.clear() }, enabled = msgs.isNotEmpty()) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "Sohbeti temizle", tint = K.Muted)
            }
        }

        // Otomatik mod durumu
        if (auto) {
            Text(
                when {
                    speaker.speaking -> "Okunuyor…"
                    listener.partial.isNotBlank() -> listener.partial
                    else -> "Çevriliyor…"
                } + "  ·  ${left.name} ↔ ${right.name}",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                textAlign = TextAlign.Center,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = K.Blue
            )
        }

        // İki mikrofon
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SideMic(
                lang = left,
                listening = !auto && listener.listening && activeLeft == true,
                onClick = { listen(true) },
                modifier = Modifier.weight(1f)
            )
            AutoButton(
                on = auto,
                onClick = { toggleAuto() },
                modifier = Modifier.weight(1f)
            )
            SideMic(
                lang = right,
                listening = !auto && listener.listening && activeLeft == false,
                onClick = { listen(false) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (askDownload) {
        val dl = WhisperPack.progress
        AlertDialog(
            onDismissRequest = { askDownload = false },
            title = { Text("Yapay zeka ses paketi gerekli") },
            text = {
                Text(
                    when {
                        WhisperPack.installed -> "Paket hazır! OTO düğmesine tekrar bas."
                        dl != null -> "İniyor… %$dl\nWi-Fi'de kal. Bu pencereyi kapatabilirsin, arkada inmeye devam eder."
                        WhisperPack.failure != null -> WhisperPack.failure ?: ""
                        else -> "Otomatik modda telefon kimin hangi dilde konuştuğunu yapay zeka ile anlar. " +
                            "Bunun için paket bir kez indirilir (~375 MB, Wi-Fi ile). Sonra internetsiz çalışır."
                    }
                )
            },
            confirmButton = {
                if (!WhisperPack.installed && dl == null) {
                    TextButton(onClick = { WhisperPack.download() }) { Text("İndir") }
                }
            },
            dismissButton = {
                TextButton(onClick = { askDownload = false }) { Text("Kapat") }
            }
        )
    }

    val shown = big
    if (shown != null) {
        val toLang = if (shown.fromLeft) right else left
        Dialog(
            onDismissRequest = { big = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(K.Blue)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = { speaker.speak(shown.translated, false, toLang.locale) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Sesli oku", tint = K.White)
                    }
                    IconButton(onClick = { big = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = K.White)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    shown.translated,
                    fontSize = 40.sp,
                    lineHeight = 48.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = K.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.size(24.dp))
                Text(
                    shown.original,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    color = K.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SideMic(lang: Lang, listening: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        MicButton(
            listening = listening,
            onClick = onClick,
            modifier = Modifier
                .size(72.dp)
                .heightIn(min = 72.dp)
        )
        Spacer(Modifier.size(6.dp))
        Text(
            lang.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (listening) K.Blue else K.Ink
        )
    }
}

@Composable
private fun AutoButton(on: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(if (on) K.Blue else K.Card)
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (on) "Otomatik modu kapat" else "Otomatik konuşma",
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Autorenew,
                contentDescription = null,
                tint = if (on) K.White else K.Blue,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.size(6.dp))
        Text(
            if (on) "OTO açık" else "OTO",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (on) K.Blue else K.Ink
        )
    }
}
