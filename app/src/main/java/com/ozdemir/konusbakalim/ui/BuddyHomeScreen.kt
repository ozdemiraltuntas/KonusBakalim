package com.ozdemir.konusbakalim.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.avatar.AvatarEngine
import com.ozdemir.konusbakalim.avatar.Teacher
import com.ozdemir.konusbakalim.avatar.Teachers
import com.ozdemir.konusbakalim.buddy.BuddyStore
import com.ozdemir.konusbakalim.buddy.CHAT_TOPICS
import com.ozdemir.konusbakalim.buddy.Level

/** "Arkadaşım" sekmesi: kiminle, ne hakkında konuşacağını seç ve görüntülü ara. */
@Composable
fun BuddyHomeScreen(
    engine: AvatarEngine,
    store: BuddyStore,
    onCall: () -> Unit,
    onOfflineLesson: () -> Unit
) {
    val context = LocalContext.current
    val t = Teachers.current
    val installed = remember(t, engine.version) { engine.isInstalled(t) }
    var keyDialog by remember { mutableStateOf(false) }
    if (keyDialog) KeyDialog(store) { keyDialog = false }

    Column(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column {
            Text("Kiminle konuşalım?", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
            Text("Karşındaki sanal bir arkadaş. Yanlış yapmaktan çekinme.", fontSize = 14.sp, color = K.Muted)
        }

        Teachers.ALL.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { x -> TeacherCard(x, x == t, Modifier.weight(1f)) { Teachers.select(context, x) } }
            }
        }

        if (store.sessions > 0) {
            Card {
                Text("Kaldığımız yer", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
                Text(
                    "${store.sessions} sohbet yaptık. Son konumuz: ${store.lastTopic ?: "Günlük sohbet"}. ${t.name} oradan devam edecek.",
                    fontSize = 14.sp, lineHeight = 20.sp, color = K.Muted
                )
            }
        }

        Section("Konu") {
            CHAT_TOPICS.forEach { Choice(it.title, it == store.topic) { store.pickTopic(it) } }
        }
        Section("İngilizcem") {
            Level.entries.forEach { Choice(it.title, it == store.level) { store.pickLevel(it) } }
        }

        // Canlı görüntü paketi
        if (!installed) {
            Card {
                Text("${t.name} için canlı görüntü", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
                val p = engine.progress
                if (p != null) {
                    Text("${engine.progressText} · %$p", fontSize = 14.sp, color = K.Muted)
                    ProgressLine(p / 100f, Modifier.fillMaxWidth())
                } else {
                    Text(
                        "Bir kez iner (${if (engine.baseInstalled()) "30" else "170"} MB, Wi-Fi önerilir). İndirmezsen fotoğrafıyla konuşursun.",
                        fontSize = 14.sp, lineHeight = 20.sp, color = K.Muted
                    )
                    engine.downloadError?.let { Text(it, fontSize = 14.sp, color = K.TipIcon, fontWeight = FontWeight.SemiBold) }
                    OutlineButton("Görüntüyü indir", { engine.download(t) }, Modifier.fillMaxWidth(), filled = true)
                }
            }
        }

        if (!store.hasKey) {
            Card {
                Text("Sohbet anahtarı gerekli", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
                Text(
                    "Serbest konuşma Google'ın yapay zekasıyla çalışır. Ücretsiz anahtarı bir kez alıp yapıştırman yeterli.",
                    fontSize = 14.sp, lineHeight = 20.sp, color = K.Muted
                )
                OutlineButton("Anahtarı ekle", { keyDialog = true }, Modifier.fillMaxWidth(), filled = true)
            }
        }

        PrimaryButton(
            text = "${t.name} ile görüntülü konuş",
            onClick = { if (store.hasKey) onCall() else keyDialog = true },
            enabled = engine.progress == null,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Filled.Videocam
        )
        OutlineButton("İnternetsiz ders yap", onOfflineLesson, Modifier.fillMaxWidth())

        if (store.corrections.isNotEmpty()) {
            Text("Düzeltmelerim", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
            store.corrections.take(10).forEach { CorrectionCard(it.said, it.correct, it.why) }
        }

        if (store.hasKey) {
            TextButton(onClick = { keyDialog = true }) { Text("Sohbet anahtarını değiştir", fontWeight = FontWeight.Bold, color = K.Blue) }
        }
        Text(
            "Powered by Duix.com · Canlı görüntü telefonda çizilir. Açılırken telefon modeli ve uygulama adı görüntü motorunun üreticisine (Duix) bildirilir; sesin gönderilmez.",
            fontSize = 12.sp, lineHeight = 17.sp, color = K.Muted
        )
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(K.Card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) { content() }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { content() }
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) K.Blue else K.Card)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (selected) K.White else K.Ink)
    }
}

@Composable
private fun TeacherCard(t: Teacher, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .aspectRatio(0.78f)
            .clip(shape)
            .then(if (selected) Modifier.border(4.dp, K.Orange, shape) else Modifier)
            .clickable(role = Role.RadioButton, onClickLabel = t.name, onClick = onClick)
    ) {
        Image(
            painterResource(t.photo), contentDescription = t.name,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B0F24))))
                .padding(start = 14.dp, end = 14.dp, top = 28.dp, bottom = 14.dp)
        ) {
            Text(t.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = K.White)
            Text(t.about, fontSize = 13.sp, color = K.White)
        }
        if (selected) {
            Icon(
                Icons.Filled.CheckCircle, contentDescription = "Seçili", tint = K.Orange,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(99.dp)).background(K.White)
            )
        }
    }
}

@Composable
fun CorrectionCard(said: String, correct: String, why: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(K.Card)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (said.isNotBlank()) Text("Dedin: $said", fontSize = 14.sp, color = K.Muted)
        Text(correct, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = K.Green)
        if (why.isNotBlank()) Text(why, fontSize = 14.sp, lineHeight = 20.sp, color = K.Ink)
    }
}

@Composable
private fun KeyDialog(store: BuddyStore, onClose: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var adult by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = K.Card,
        title = { Text("Ücretsiz sohbet anahtarı", fontWeight = FontWeight.ExtraBold, color = K.Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Aşağıdaki düğmeye bas, Google hesabınla gir.", fontSize = 15.sp, color = K.Ink)
                Text("2. \"Create API key\" düğmesine bas, çıkan anahtarı kopyala.", fontSize = 15.sp, color = K.Ink)
                Text("3. Buraya dön, \"Yapıştır\"a ve \"Kaydet\"e bas.", fontSize = 15.sp, color = K.Ink)
                OutlineButton("Google sayfasını aç", {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                    } catch (_: Exception) {
                        err = "Tarayıcı açılamadı."
                    }
                }, Modifier.fillMaxWidth(), filled = true)
                OutlinedTextField(
                    value = text, onValueChange = { text = it.trim() },
                    label = { Text("Anahtar") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlineButton("Yapıştır", {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim() ?: ""
                }, Modifier.fillMaxWidth())
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { adult = !adult },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = adult, onCheckedChange = { adult = it })
                    Text("18 yaşından büyüğüm (Google'ın şartı).", fontSize = 14.sp, color = K.Ink)
                }
                Text(
                    "Anahtar bu telefonda şifreli saklanır. Ücretsiz kullanımda Google konuşmaları ürünlerini geliştirmek için kullanabilir; özel bilgilerini söyleme.",
                    fontSize = 13.sp, lineHeight = 18.sp, color = K.Muted
                )
                err?.let { Text(it, fontSize = 14.sp, color = K.TipIcon, fontWeight = FontWeight.SemiBold) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    text.length < 20 || text.any { it.isWhitespace() } -> err = "Bu bir anahtara benzemiyor. Tamamını kopyaladığından emin ol."
                    !adult -> err = "Devam etmek için yaş kutusunu işaretle."
                    store.saveKey(text) -> onClose()
                    else -> err = "Anahtar kaydedilemedi, tekrar dene."
                }
            }) { Text("Kaydet", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Vazgeç") } }
    )
}
