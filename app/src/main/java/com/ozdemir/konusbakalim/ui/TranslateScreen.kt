package com.ozdemir.konusbakalim.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.Lang
import com.ozdemir.konusbakalim.data.SavedItem
import com.ozdemir.konusbakalim.data.SavedStore
import com.ozdemir.konusbakalim.data.langOf
import com.ozdemir.konusbakalim.speech.Listener
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.speech.VoskModels
import com.ozdemir.konusbakalim.speech.VoiceStatus
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import com.ozdemir.konusbakalim.translate.TextReader
import kotlinx.coroutines.delay

/** Cep Çevirmeni: Yazı, Konuşma ve Kamera bölümleri. */
@Composable
fun TranslateScreen(
    translator: OfflineTranslator,
    saved: SavedStore,
    reader: TextReader,
    speaker: Speaker,
    listener: Listener,
    withMic: (() -> Unit) -> Unit,
    voskModels: VoskModels,
    mode: Int,
    onModeChange: (Int) -> Unit,
    onOpenLiveCamera: () -> Unit,
    onOpenCaptions: (Boolean) -> Unit,
    onOpenPrep: () -> Unit
) {
    var picking by remember { mutableStateOf<String?>(null) } // "left" ya da "right"
    val left = langOf(saved.left)
    val right = langOf(saved.right)

    Column(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Cep Çevirmeni",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = K.Ink,
                modifier = Modifier.weight(1f)
            )
            // Yolculuğa hazırlık: küçük düğme
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(K.GreenSoft)
                    .clickable(role = Role.Button, onClickLabel = "Yolculuğa hazırlık", onClick = onOpenPrep)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Luggage, contentDescription = null, tint = K.GreenText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Yolculuğa hazırlık", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = K.GreenText)
            }
        }
        Spacer(Modifier.size(14.dp))

        // Bölüm seçimi
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(K.Card)
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModeTab("Yazı", Icons.Filled.TextFields, mode == 0, Modifier.weight(1f)) { onModeChange(0) }
            ModeTab("Konuşma", Icons.Filled.Forum, mode == 1, Modifier.weight(1f)) { onModeChange(1) }
            ModeTab("Kamera", Icons.Filled.CameraAlt, mode == 2, Modifier.weight(1f)) { onModeChange(2) }
            ModeTab("Altyazı", Icons.Filled.Subtitles, mode == 3, Modifier.weight(1f)) { onModeChange(3) }
        }
        Spacer(Modifier.size(12.dp))

        // Dil çubuğu
        Row(verticalAlignment = Alignment.CenterVertically) {
            LangButton(left, Modifier.weight(1f)) { picking = "left" }
            IconButton(onClick = { saved.setLanguages(right.code, left.code) }) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = "Dilleri değiştir", tint = K.Blue)
            }
            LangButton(right, Modifier.weight(1f)) { picking = "right" }
        }

        // Eksik dil paketleri
        listOf(left, right).distinct().filter { !translator.isReady(it.code) }.forEach { lang ->
            Spacer(Modifier.size(10.dp))
            DownloadCard(lang, translator)
        }

        // Eksik ses paketleri (sesli okuma için)
        val v = speaker.version // ses paketleri değişince yeniden kontrol et
        listOf(left, right).distinct().forEach { lang ->
            val st = if (v >= 0) speaker.voiceStatus(lang.locale) else VoiceStatus.UNKNOWN
            if (st == VoiceStatus.NEEDS_DOWNLOAD || st == VoiceStatus.NOT_SUPPORTED) {
                Spacer(Modifier.size(10.dp))
                VoiceCard(lang, st, speaker)
            }
        }
        Spacer(Modifier.size(12.dp))

        Box(Modifier.weight(1f)) {
            when (mode) {
                0 -> TextPane(left, right, translator, saved, speaker, listener, withMic)
                1 -> ConversationPane(left, right, translator, speaker, listener, withMic)
                2 -> CameraPane(left, right, translator, reader, speaker, onOpenLiveCamera)
                else -> CaptionStartPane(left, right, translator, voskModels, withMic, onOpenCaptions)
            }
        }
    }

    val side = picking
    if (side != null) {
        LanguagePicker(
            title = if (side == "left") "Senin dilin" else "Karşı dil",
            selected = if (side == "left") left.code else right.code,
            translator = translator,
            onPick = { lang ->
                if (side == "left") saved.setLanguages(lang.code, right.code)
                else saved.setLanguages(left.code, lang.code)
                picking = null
            },
            onDismiss = { picking = null }
        )
    }
}

@Composable
private fun ModeTab(text: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(if (selected) Modifier.background(K.Hero) else Modifier.background(K.Card))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) K.White else K.Muted, modifier = Modifier.size(20.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) K.White else K.Muted, maxLines = 1)
    }
}

/** Dilin sesli okuma paketi yoksa uyarı + indirme düğmesi. */
@Composable
private fun VoiceCard(lang: Lang, status: VoiceStatus, speaker: Speaker) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(K.BlueSoft)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (status == VoiceStatus.NOT_SUPPORTED && !speaker.hasGoogleEngine())
                "Telefonun seslendirme motoru ${lang.name} okuyamıyor. \"Google Konuşma Hizmetleri\" uygulamasını yükle."
            else
                "${lang.name} sesli okuma paketi telefonda yok. Bir kez indir, sonra internetsiz sesli okur.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = K.BlueDark,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        OutlineButton(
            text = if (speaker.hasGoogleEngine()) "Sesi indir" else "Yükle",
            icon = Icons.Filled.Download,
            filled = true,
            onClick = { speaker.openVoiceDownload() }
        )
    }
}

/** Altyazı bölümü: açıklama + başlat düğmesi. */
@Composable
private fun CaptionStartPane(
    left: Lang,
    right: Lang,
    translator: OfflineTranslator,
    voskModels: VoskModels,
    withMic: (() -> Unit) -> Unit,
    onOpen: (Boolean) -> Unit
) {
    val ready = translator.isReady(left.code) && translator.isReady(right.code)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(K.Card)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Film ve haber altyazısı", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
            Text(
                "${right.name} film, dizi ya da haber izlerken telefonu TV'nin veya hoparlörün yakınına koy. " +
                    "Konuşmalar dinlenir ve ${left.name} altyazı olarak tam ekranda büyük yazıyla görünür.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = K.Muted
            )
            Text("${right.name} → ${left.name}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = K.Blue)
            PrimaryButton(
                text = "Altyazıyı başlat",
                onClick = { withMic { onOpen(false) } },
                enabled = ready,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Subtitles
            )
            OutlineButton(
                text = "Sesli tercüman (yazı + ses)",
                onClick = { if (ready) withMic { onOpen(true) } },
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                filled = true
            )
            Text(
                "Sesli tercüman çeviriyi ${left.name} olarak sesli de okur. Kulaklık takarsan film sesini kesmeden okur.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = K.Muted
            )
            if (!ready) {
                Text("Önce yukarıdan dil paketlerini indir.", fontSize = 13.sp, color = K.TipIcon)
            }
        }
        ContinuousCard(right, voskModels)
        TipCard(
            title = "İnternetsiz kullanmak için:",
            body = "Google uygulaması > Ayarlar > Ses > Çevrimdışı konuşma tanıma bölümünden ${right.name} paketini indir. " +
                "Ses ne kadar net gelirse altyazı o kadar doğru olur."
        )
    }
}

@Composable
private fun LangButton(lang: Lang, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(K.Card)
            .clickable(role = Role.Button, onClickLabel = "Dil seç", onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(lang.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = K.Ink, maxLines = 1)
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = K.Muted)
    }
}

@Composable
private fun DownloadCard(lang: Lang, translator: OfflineTranslator) {
    val busy = translator.downloading.contains(lang.code)
    val failure = translator.failures[lang.code]
    var seconds by remember { mutableIntStateOf(0) }

    // İndirme sürerken her 2 saniyede bir kontrol et ve süreyi göster
    LaunchedEffect(busy) {
        while (busy) {
            seconds = translator.secondsSince(lang.code)
            translator.refresh()
            delay(2000)
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(K.OrangeSoft)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    busy -> "${lang.name} paketi indiriliyor… $seconds sn\nUygulamayı kapatma, ekranı açık tut."
                    failure != null -> failure
                    else -> "${lang.name} paketi telefonda yok (~30 MB). Bir kez internetle indir, sonra internetsiz çalışır."
                },
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = K.TipText,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            if (!busy) {
                OutlineButton(
                    text = if (failure != null) "Tekrar dene" else "İndir",
                    icon = Icons.Filled.Download,
                    filled = true,
                    onClick = { translator.download(lang.code) }
                )
            }
        }
        if (busy) {
            ProgressLine(
                fraction = (seconds % 60) / 60f,
                modifier = Modifier.fillMaxWidth(),
                color = K.Orange,
                track = K.Card
            )
        }
        if (busy && seconds >= 90) {
            Text(
                "Uzun sürüyor. Wi-Fi'ye bağlı olduğundan ve Google Play Hizmetleri'nin güncel olduğundan emin ol.",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = K.TipText
            )
            OutlineButton(
                text = "Durdur ve tekrar dene",
                onClick = {
                    translator.resetDownload(lang.code)
                    translator.download(lang.code)
                }
            )
        }
    }
}

/** Yazı bölümü: yaz ya da konuş, anında çevirsin. */
@Composable
private fun TextPane(
    left: Lang,
    right: Lang,
    translator: OfflineTranslator,
    saved: SavedStore,
    speaker: Speaker,
    listener: Listener,
    withMic: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var speakAfter by remember { mutableStateOf(false) }
    val ready = translator.isReady(left.code) && translator.isReady(right.code)

    LaunchedEffect(input, left.code, right.code, ready) {
        error = null
        if (input.isBlank()) {
            output = ""
            return@LaunchedEffect
        }
        if (!ready) return@LaunchedEffect
        delay(350)
        val asked = input
        translator.translate(
            asked, left.code, right.code,
            onResult = { r ->
                if (asked == input) {
                    output = r
                    if (speakAfter) {
                        speakAfter = false
                        if (!speaker.speak(r, false, right.locale)) {
                            Toast.makeText(context, "${right.name} için ses paketi yok.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onError = { e -> error = e }
        )
    }

    fun say(text: String, lang: Lang) {
        if (!speaker.speak(text, false, lang.locale)) {
            Toast.makeText(
                context,
                "${lang.name} ses paketi yok. Ayarlar > Metin okuma bölümünden indirebilirsin.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Giriş kartı
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(K.Card)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(left.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = K.Muted)
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Yaz ya da mikrofona konuş") },
                minLines = 3,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 20.sp, color = K.Ink),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = K.Blue,
                    unfocusedBorderColor = K.Line
                )
            )
            if (listener.listening) {
                Text(
                    if (listener.partial.isBlank()) "Dinliyorum…" else listener.partial,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = K.Blue
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                MicButton(
                    listening = listener.listening,
                    onClick = {
                        if (listener.listening) {
                            listener.finish()
                        } else {
                            withMic {
                                speaker.stop()
                                listener.start(
                                    onText = { alts ->
                                        speakAfter = true
                                        input = alts.first()
                                    },
                                    onFail = { e -> error = e },
                                    language = left.tag
                                )
                            }
                        }
                    },
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { say(input, left) }, enabled = input.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Dinle", tint = K.Muted)
                }
                IconButton(onClick = { input = ""; output = "" }, enabled = input.isNotBlank()) {
                    Icon(Icons.Filled.Close, contentDescription = "Temizle", tint = K.Muted)
                }
            }
        }

        // Sonuç kartı
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(K.Blue)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(right.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = K.White.copy(alpha = 0.85f))
            Text(
                when {
                    output.isNotBlank() -> output
                    !ready -> "Çeviri için önce dil paketini indir."
                    else -> "Çeviri burada görünecek"
                },
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                color = if (output.isNotBlank()) K.White else K.White.copy(alpha = 0.7f)
            )
            val e = error
            if (e != null) Text(e, fontSize = 13.sp, color = K.White)
            if (output.isNotBlank()) {
                val isSaved = saved.isSaved(left.code, right.code, input)
                Row {
                    IconButton(onClick = { say(output, right) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Çeviriyi dinle", tint = K.White)
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(output))
                        Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Kopyala", tint = K.White)
                    }
                    IconButton(onClick = { saved.toggle(SavedItem(left.code, right.code, input.trim(), output)) }) {
                        Icon(
                            if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isSaved) "Kayıttan çıkar" else "Kaydet",
                            tint = K.White
                        )
                    }
                }
            }
        }

        // Kaydedilenler
        if (saved.items.isNotEmpty()) {
            Text(
                "Kaydedilenler",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = K.Ink,
                modifier = Modifier.padding(top = 6.dp)
            )
            saved.items.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(K.Card)
                        .clickable { say(item.target, langOf(item.to)) }
                        .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.source, fontSize = 13.sp, color = K.Muted)
                        Text(item.target, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink)
                        Text(
                            "${langOf(item.from).name} → ${langOf(item.to).name}",
                            fontSize = 11.sp,
                            color = K.Muted
                        )
                    }
                    IconButton(onClick = { saved.remove(item) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Sil", tint = K.Muted)
                    }
                }
            }
        }
    }
}

/** Kesintisiz dinleme paketi kartı (Altyazı bölümü). */
@Composable
private fun ContinuousCard(lang: Lang, models: VoskModels) {
    val code = lang.code
    val installed = models.isInstalled(code)
    val percent = models.progress[code]
    val failure = models.failures[code]
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(if (installed) K.GreenSoft else K.Card)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "Kesintisiz dinleme · ${lang.name}",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (installed) K.GreenText else K.Ink
        )
        when {
            !models.supports(code) -> Text(
                "${lang.name} için kesintisiz paket yok. Telefonun ses tanıması kullanılır; uzun konuşmalarda arada kelime kaçabilir.",
                fontSize = 13.sp, lineHeight = 18.sp, color = K.Muted
            )
            installed -> Text(
                "Hazır. Mikrofon hiç kapanmaz, konuşma kaçmaz. İnternet gerekmez.",
                fontSize = 13.sp, lineHeight = 18.sp, color = K.GreenText
            )
            percent != null -> {
                Text("İndiriliyor… %$percent", fontSize = 13.sp, color = K.Blue, fontWeight = FontWeight.Bold)
                ProgressLine(fraction = percent / 100f, modifier = Modifier.fillMaxWidth())
            }
            else -> {
                Text(
                    "Uygulamanın kendi internetsiz dinleme paketi (~40 MB). Bir kez indir: altyazıda konuşma kaçmaz, ayrıca Yazı, Konuşma ve dersler internet yokken de mikrofonla çalışır.",
                    fontSize = 13.sp, lineHeight = 18.sp, color = K.Muted
                )
                if (failure != null) Text(failure, fontSize = 13.sp, color = K.TipIcon)
                OutlineButton(
                    text = if (failure != null) "Tekrar dene" else "Paketi indir",
                    icon = Icons.Filled.Download,
                    filled = true,
                    onClick = { models.download(code) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (installed) {
            Text(
                "Not: Bu motor telefonun kendi ses tanımasından biraz daha az doğru olabilir ama hiç durmaz.",
                fontSize = 12.sp, lineHeight = 17.sp, color = K.Muted
            )
        }
    }
}
