package com.ozdemir.konusbakalim.ui

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ozdemir.konusbakalim.data.Lang
import com.ozdemir.konusbakalim.speech.CaptionEngine
import com.ozdemir.konusbakalim.speech.CaptionListener
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.speech.VoskCaption
import com.ozdemir.konusbakalim.speech.SegmentedCaption
import com.ozdemir.konusbakalim.speech.OnDevicePacks
import com.ozdemir.konusbakalim.speech.OdStatus
import androidx.compose.foundation.clickable
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import kotlinx.coroutines.delay

private data class CaptionLine(val original: String, val translated: String)

private val CaptionYellow = Color(0xFFFFE27A)

/** Kulaklık takılı mı? (takılıysa dinlemeyi hiç durdurmadan sesli okur) */
private fun hasHeadset(context: Context): Boolean {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
    return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
    }
}

/**
 * Altyazı / sesli tercüman: film, dizi, haber izlerken konuşmaları dinler,
 * çevirip büyük yazıyla gösterir (istenirse sesli de okur).
 * Kesintisiz paket yüklüyse mikrofon hiç kapanmaz.
 */
@Composable
fun CaptionScreen(
    from: Lang,
    to: Lang,
    translator: OfflineTranslator,
    google: CaptionListener,
    vosk: VoskCaption,
    speaker: Speaker,
    startWithVoice: Boolean,
    onSwap: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lines = remember { mutableStateListOf<CaptionLine>() }
    var partialTr by remember { mutableStateOf("") }
    var size by remember { mutableFloatStateOf(30f) }
    var showOriginal by remember { mutableStateOf(true) }
    var paused by remember { mutableStateOf(false) }
    var speakAloud by remember { mutableStateOf(startWithVoice) }
    val speakNow by rememberUpdatedState(speakAloud)
    val ready = translator.isReady(from.code) && translator.isReady(to.code)

    // 1) Google'ın telefondaki ses tanıması, kesintisiz (en doğru)
    // 2) Kesintisiz paket (Vosk)  3) Telefonun ses tanıması (arada kaçırabilir)
    val seg = remember { SegmentedCaption(context) }
    LaunchedEffect(from.tag) { OnDevicePacks.check(context, from.tag) }
    val odStatus = OnDevicePacks.statusOf(from.tag)
    val useSeg = seg.canUse(from.tag)
    val useVosk = !useSeg && vosk.canUse(from.code)
    val engine: CaptionEngine = when {
        useSeg -> seg
        useVosk -> vosk
        else -> google
    }
    KeepScreenOn()

    // Uygulamaya geri dönülünce dinlemeyi yeniden başlat
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Dinlemeyi başlat / durdur
    LaunchedEffect(from.code, to.code, paused, ready, resumeTick, useVosk, useSeg) {
        google.stop()
        vosk.stop()
        seg.stop()
        if (paused || !ready) return@LaunchedEffect
        engine.start(from.tag) { text ->
            // Erkek konuşuyorsa erkek, kadın konuşuyorsa kadın sesiyle okunur
            val who = engine.lastVoice
            translator.translate(
                text, from.code, to.code,
                onResult = { r ->
                    lines.add(CaptionLine(text, r))
                    while (lines.size > 40) lines.removeAt(0)
                    partialTr = ""
                    if (speakNow && !speaker.speakQueued(r, to.locale, who)) {
                        Toast.makeText(context, "${to.name} ses paketi yok. Çevirmen ekranından \"Sesi indir\".", Toast.LENGTH_SHORT).show()
                    }
                },
                onError = { lines.add(CaptionLine(text, "")) }
            )
        }
    }

    // Kulaklık yokken: okuma sırasında dinlemeyi beklet (telefon kendi sesini duymasın)
    val speakingNow = speaker.speaking
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(speakingNow, speakAloud, useVosk, useSeg) {
        if (speakAloud && speakingNow && !hasHeadset(context)) {
            if (!holding) {
                holding = true
                engine.setHold(true)
            }
        } else if (holding) {
            delay(300)
            holding = false
            engine.setHold(false)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            google.stop()
            vosk.stop()
            seg.stop()
            speaker.stop()
        }
    }

    // Konuşma sürerken yarım cümleyi de çevir (anlık görünsün)
    val partial = engine.partial
    LaunchedEffect(partial) {
        if (partial.isBlank()) {
            partialTr = ""
            return@LaunchedEffect
        }
        delay(150)
        translator.translate(
            partial, from.code, to.code,
            onResult = { r -> if (engine.partial.isNotBlank()) partialTr = r },
            onError = {}
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Altyazılar (alttan yukarı)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 120.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.Bottom)
        ) {
            val err = engine.error
            when {
                !ready -> Info("Çeviri için önce Çevirmen ekranından ${from.name} ve ${to.name} paketlerini indir.")
                err != null -> Info(err)
                lines.isEmpty() && partial.isBlank() && !paused ->
                    Info(
                        "Dinliyorum… Telefonu TV'nin ya da hoparlörün yakınına koy. " +
                            "${from.name} konuşmalar ${to.name} altyazı olarak burada görünecek." +
                            if (!useVosk && !useSeg) "\n\nİpucu: Altyazı sekmesinden \"Kesintisiz dinleme\" paketini indirirsen konuşma hiç kaçmaz." else ""
                    )
                paused && lines.isEmpty() -> Info("Duraklatıldı.")
            }

            // Google'ın daha doğru ses paketi indirilebilir
            if (!useSeg && android.os.Build.VERSION.SDK_INT >= 33 &&
                (odStatus == OdStatus.AVAILABLE || odStatus == OdStatus.PENDING)
            ) {
                Text(
                    if (odStatus == OdStatus.PENDING) "Google ses paketi iniyor… Bitince çok daha doğru ve kesintisiz dinler."
                    else "👉 Daha doğru dinleme için dokun: Google'ın ${from.name} ses paketini indir (bir kez, Wi-Fi ile)",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CaptionYellow.copy(alpha = 0.18f))
                        .clickable(enabled = odStatus == OdStatus.AVAILABLE) { OnDevicePacks.download(context, from.tag) }
                        .padding(14.dp),
                    color = CaptionYellow,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (speakAloud && !hasHeadset(context)) {
                Text(
                    "Sesli okuma açık · Kulaklık takarsan dinleme hiç durmaz.",
                    color = CaptionYellow.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
            }

            val recent = lines.takeLast(4)
            recent.forEachIndexed { i, line ->
                val latest = i == recent.lastIndex && partial.isBlank()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (showOriginal) {
                        Text(
                            line.original,
                            color = Color.White.copy(alpha = if (latest) 0.65f else 0.35f),
                            fontSize = (size * 0.5f).sp,
                            lineHeight = (size * 0.62f).sp
                        )
                    }
                    Text(
                        line.translated.ifBlank { line.original },
                        color = if (latest) Color.White else Color.White.copy(alpha = 0.5f),
                        fontSize = (if (latest) size else size * 0.72f).sp,
                        lineHeight = ((if (latest) size else size * 0.72f) * 1.2f).sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Şu an konuşulan (yarım) cümle
            if (partial.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (showOriginal) {
                        Text(
                            partial,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = (size * 0.5f).sp,
                            lineHeight = (size * 0.62f).sp
                        )
                    }
                    if (partialTr.isNotBlank()) {
                        Text(
                            partialTr,
                            color = CaptionYellow,
                            fontSize = size.sp,
                            lineHeight = (size * 1.2f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Üst saydam çubuk
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                GlassButton(Icons.Filled.Close, "Kapat", onClose)
                Spacer(Modifier.weight(1f))
                GlassPill("${from.name} → ${to.name}", Icons.Filled.SwapHoriz, onSwap)
                Spacer(Modifier.weight(1f))
                GlassButton(
                    if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    if (paused) "Devam et" else "Duraklat",
                    { paused = !paused },
                    active = paused
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassButton(Icons.Filled.TextDecrease, "Yazıyı küçült", { size = (size - 4f).coerceAtLeast(18f) })
                GlassButton(Icons.Filled.TextIncrease, "Yazıyı büyüt", { size = (size + 4f).coerceAtMost(56f) })
                GlassButton(
                    if (showOriginal) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    if (showOriginal) "Orijinali gizle" else "Orijinali göster",
                    { showOriginal = !showOriginal }
                )
                GlassButton(
                    if (speakAloud) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    if (speakAloud) "Sesli okumayı kapat" else "Sesli oku",
                    {
                        speakAloud = !speakAloud
                        if (!speakAloud) speaker.stop()
                    },
                    active = speakAloud
                )
                GlassButton(Icons.Filled.DeleteSweep, "Temizle", { lines.clear() })
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (engine.running) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    when {
                        useSeg -> "Google kesintisiz dinleme"
                        useVosk -> "Kesintisiz dinleme (basit paket)"
                        else -> "Telefonun ses tanıması (arada kaçırabilir)"
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun Info(text: String) {
    Text(
        text,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .padding(16.dp),
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 16.sp,
        lineHeight = 22.sp
    )
}
