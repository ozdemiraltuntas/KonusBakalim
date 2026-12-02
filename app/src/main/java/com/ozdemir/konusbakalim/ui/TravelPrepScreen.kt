package com.ozdemir.konusbakalim.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.Lang
import com.ozdemir.konusbakalim.data.SavedStore
import com.ozdemir.konusbakalim.data.langOf
import com.ozdemir.konusbakalim.speech.OdStatus
import com.ozdemir.konusbakalim.speech.OnDevicePacks
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.speech.VoiceStatus
import com.ozdemir.konusbakalim.speech.VoskModels
import com.ozdemir.konusbakalim.speech.WhisperPack
import com.ozdemir.konusbakalim.translate.CameraMode
import com.ozdemir.konusbakalim.translate.OcrModels
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import kotlinx.coroutines.delay

private enum class St { OK, WARN, MISSING, BUSY }

private data class TestResult(val title: String, val ok: Boolean?, val note: String)

private fun online(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Yolculuğa hazırlık: gidilecek ülkenin dili için gereken bütün paketleri gösterir,
 * eksikleri indirir ve uçak modunda gerçek bir test yapar.
 */
@Composable
fun TravelPrepScreen(
    saved: SavedStore,
    translator: OfflineTranslator,
    voskModels: VoskModels,
    ocr: OcrModels,
    speaker: Speaker,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val me = langOf(saved.left)
    val dest = langOf(saved.right)
    var picking by remember { mutableStateOf(false) }
    var isOnline by remember { mutableStateOf(online(context)) }
    val results = remember { mutableStateListOf<TestResult>() }
    var testing by remember { mutableStateOf(false) }
    var testRun by remember { mutableIntStateOf(0) }
    val v = speaker.version // ses paketi değişince yeniden oku

    // İnternet durumunu ara ara yenile (uçak modu açılıp kapanınca görünsün)
    LaunchedEffect(Unit) {
        while (true) {
            isOnline = online(context)
            delay(2000)
        }
    }

    // ------------------------------------------------------------ durumlar
    val transOk = translator.isReady(dest.code) && translator.isReady(me.code)
    val transBusy = translator.downloading.contains(dest.code) || translator.downloading.contains(me.code)

    fun voskState(code: String): Pair<St, String> = when {
        !voskModels.supports(code) -> St.WARN to "İnternetsiz paket yok · internet varken çalışır"
        voskModels.isInstalled(code) -> St.OK to "Hazır · internetsiz çalışır"
        voskModels.isDownloading(code) -> St.BUSY to "İndiriliyor… %${voskModels.progress[code] ?: 0}"
        voskModels.failures[code] != null -> St.MISSING to (voskModels.failures[code] ?: "")
        else -> St.MISSING to "İndirilmedi (~40 MB)"
    }

    // Telefonun kendi internetsiz konuşma paketi (bizim paketimizin olmadığı diller için)
    LaunchedEffect(dest.tag) { OnDevicePacks.check(context, dest.tag) }
    val od = OnDevicePacks.statusOf(dest.tag)

    fun whisperState(): Pair<St, String> = when {
        WhisperPack.installed -> St.OK to "Hazır · yapay zeka ile internetsiz anlar (yazı 1-3 sn'de gelir)"
        WhisperPack.downloading -> St.BUSY to "Yapay zeka paketi iniyor… %${WhisperPack.progress ?: 0} (Wi-Fi'de kal)"
        WhisperPack.failure != null -> St.MISSING to (WhisperPack.failure ?: "")
        else -> St.MISSING to "Yapay zeka ses paketini indir (~375 MB, bir kez, Wi-Fi ile)"
    }

    fun listenState(lang: Lang): Pair<St, String> {
        if (voskModels.supports(lang.code)) return voskState(lang.code)
        if (od != OdStatus.INSTALLED && WhisperPack.supports(lang.code)) return whisperState()
        return when (od) {
            OdStatus.INSTALLED -> St.OK to "Hazır · telefonun internetsiz paketi"
            OdStatus.PENDING -> St.BUSY to "Telefon paketi indiriyor… (birkaç dakika sürebilir)"
            OdStatus.AVAILABLE -> St.MISSING to "Telefona internetsiz paket indirilebilir"
            OdStatus.UNSUPPORTED -> St.WARN to "Telefonun servisi bu dili internetsiz bilmiyor · internet varken çalışır"
            OdStatus.NO_SERVICE -> St.WARN to "Telefonda internetsiz ses servisi yok · internet varken çalışır"
            OdStatus.UNKNOWN -> St.WARN to "Kontrol edilemedi · internet varken çalışır"
        }
    }

    fun voiceState(lang: Lang): Pair<St, String> {
        val st = if (v >= 0) speaker.voiceStatus(lang.locale) else VoiceStatus.UNKNOWN
        return when (st) {
            VoiceStatus.OK -> St.OK to "Hazır"
            VoiceStatus.NEEDS_DOWNLOAD -> St.MISSING to "Ses paketi yok · \"Sesi indir\"e bas"
            VoiceStatus.NOT_SUPPORTED -> St.MISSING to "Telefonun seslendirme motoru bu dili bilmiyor · Google Konuşma Hizmetleri'ni yükle"
            VoiceStatus.UNKNOWN -> St.WARN to "Kontrol edilemedi"
        }
    }

    val camState: Pair<St, String> = when (OcrModels.modeOf(dest.code)) {
        CameraMode.LATIN -> St.OK to "Hazır (uygulamada dahili)"
        CameraMode.NONE -> St.WARN to "Bu alfabe henüz desteklenmiyor"
        CameraMode.TESSERACT -> when {
            ocr.isInstalled(dest.code) -> St.OK to "Hazır · internetsiz çalışır"
            ocr.isDownloading(dest.code) -> St.BUSY to "İndiriliyor… %${ocr.progress[dest.code] ?: 0}"
            ocr.failures[dest.code] != null -> St.MISSING to (ocr.failures[dest.code] ?: "")
            else -> St.MISSING to "İndirilmedi (birkaç MB)"
        }
    }

    fun downloadAll() {
        if (!translator.isReady(me.code)) translator.download(me.code)
        if (!translator.isReady(dest.code)) translator.download(dest.code)
        if (voskModels.supports(dest.code) && !voskModels.isInstalled(dest.code)) voskModels.download(dest.code)
        if (!voskModels.supports(dest.code) && OnDevicePacks.statusOf(dest.tag) == OdStatus.AVAILABLE) {
            OnDevicePacks.download(context, dest.tag)
        }
        if (!voskModels.supports(dest.code) && OnDevicePacks.statusOf(dest.tag) != OdStatus.INSTALLED &&
            WhisperPack.supports(dest.code) && !WhisperPack.installed
        ) {
            WhisperPack.download()
        }
        if (voskModels.supports(me.code) && !voskModels.isInstalled(me.code)) voskModels.download(me.code)
        if (OcrModels.modeOf(dest.code) == CameraMode.TESSERACT && !ocr.isInstalled(dest.code)) ocr.download(dest.code)
    }

    // ------------------------------------------------------------ test
    LaunchedEffect(testRun) {
        if (testRun == 0) return@LaunchedEffect
        testing = true
        results.clear()
        val main = Handler(Looper.getMainLooper())

        // 1) Yazılı çeviri
        var sample = ""
        var transDone = false
        translator.translate(
            "Merhaba, nasılsın? Su alabilir miyim?", me.code, dest.code,
            onResult = { r ->
                sample = r
                results.add(TestResult("Yazılı çeviri", true, "\"$r\""))
                transDone = true
            },
            onError = { e ->
                results.add(TestResult("Yazılı çeviri", false, e))
                transDone = true
            }
        )
        var waited = 0
        while (!transDone && waited < 8000) {
            delay(200)
            waited += 200
        }
        if (!transDone) results.add(TestResult("Yazılı çeviri", false, "Cevap gelmedi"))

        // 2) Sesli okuma
        val spoke = sample.isNotBlank() && speaker.speak(sample, false, dest.locale)
        results.add(
            TestResult(
                "Sesli okuma (${dest.name})",
                spoke,
                if (spoke) "Telefon çeviriyi okudu. Ses duyduysan hazır." else "Ses paketi eksik. \"Sesi indir\"e bas (internet varken)."
            )
        )
        delay(400)

        // 3) Dinleme paketleri
        for (lang in listOf(dest, me)) {
            if (!voskModels.supports(lang.code) && lang.code != me.code && WhisperPack.installed && WhisperPack.supports(lang.code)) {
                var wOk: Boolean? = null
                var wNote = ""
                Thread {
                    try {
                        WhisperPack.load(lang.code)
                        main.post { wOk = true; wNote = "Yapay zeka açıldı · ${lang.name} konuşmayı internetsiz anlar" }
                    } catch (t: Throwable) {
                        main.post { wOk = false; wNote = "Yapay zeka açılamadı: ${t.message ?: t.javaClass.simpleName}" }
                    }
                }.start()
                var w = 0
                while (wOk == null && w < 60000) {
                    delay(300)
                    w += 300
                }
                results.add(TestResult("Dinleme (${lang.name})", wOk ?: false, if (wOk == null) "Çok uzun sürdü" else wNote))
                continue
            }
            if (!voskModels.supports(lang.code)) {
                val installedOnPhone = lang.code != me.code && OnDevicePacks.statusOf(lang.tag) == OdStatus.INSTALLED
                results.add(
                    TestResult(
                        "Dinleme (${lang.name})",
                        when {
                            lang.code == me.code -> null
                            installedOnPhone -> true
                            else -> false
                        },
                        when {
                            lang.code == me.code -> "Telefonun kendi servisi kullanılacak"
                            installedOnPhone -> "Telefonun internetsiz paketi hazır · Konuşma'da mikrofona basıp dene"
                            else -> "İnternetsiz dinleme yok: ${lang.name} konuşmayı sadece internet varken anlar"
                        }
                    )
                )
                continue
            }
            if (!voskModels.isInstalled(lang.code)) {
                results.add(TestResult("Dinleme (${lang.name})", false, "Paket indirilmedi"))
                continue
            }
            var ok: Boolean? = null
            var note = ""
            Thread {
                try {
                    voskModels.model(lang.code)
                    main.post { ok = true; note = "Paket açıldı, internetsiz çalışır" }
                } catch (t: Throwable) {
                    main.post { ok = false; note = "Paket açılamadı: ${t.javaClass.simpleName}" }
                }
            }.start()
            var w = 0
            while (ok == null && w < 20000) {
                delay(200)
                w += 200
            }
            results.add(TestResult("Dinleme (${lang.name})", ok ?: false, if (ok == null) "Çok uzun sürdü" else note))
        }

        // 4) Kamera
        results.add(
            when (OcrModels.modeOf(dest.code)) {
                CameraMode.LATIN -> TestResult("Kamera (${dest.name})", true, "Hazır")
                CameraMode.NONE -> TestResult("Kamera (${dest.name})", false, "Bu alfabe desteklenmiyor")
                CameraMode.TESSERACT -> TestResult(
                    "Kamera (${dest.name})",
                    ocr.isInstalled(dest.code),
                    if (ocr.isInstalled(dest.code)) "Paket var · Canlı çeviride turuncu düğmeye bas" else "Kamera paketi indirilmedi"
                )
            }
        )
        testing = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = K.Ink)
            }
            Text("Yolculuğa hazırlık", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
        }
        Text(
            "Gideceğin ülkenin dilini seç. Eksikleri internet varken bir kez indir, sonra uçak modunu açıp \"Uçak modunda dene\"ye bas.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = K.Muted
        )

        // Hedef dil
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(K.Card)
                .clickable(role = Role.Button) { picking = true }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Gideceğin ülkenin dili", fontSize = 12.sp, color = K.Muted)
                Text(dest.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
            }
            Text("Değiştir", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = K.Blue)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = K.Blue)
        }

        // İnternet durumu
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (isOnline) K.BlueSoft else K.GreenSoft)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (isOnline) Icons.Filled.Wifi else Icons.Filled.AirplanemodeActive,
                contentDescription = null,
                tint = if (isOnline) K.Blue else K.Green
            )
            Spacer(Modifier.width(10.dp))
            Text(
                if (isOnline) "İnternet var · eksik paketleri şimdi indir" else "İnternet yok (uçak modu) · teste hazır",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isOnline) K.BlueDark else K.GreenText
            )
        }

        SectionTitle("${dest.name} için")
        PrepRow(
            "Yazılı çeviri",
            when {
                transOk -> St.OK to "Hazır · internetsiz çalışır"
                transBusy -> St.BUSY to "İndiriliyor…"
                else -> St.MISSING to "Çeviri paketi yok (~30 MB)"
            },
            actionLabel = "İndir",
            onAction = {
                if (!translator.isReady(me.code)) translator.download(me.code)
                if (!translator.isReady(dest.code)) translator.download(dest.code)
            }
        )
        PrepRow(
            "Konuşmayı anlama (${dest.name})",
            listenState(dest),
            actionLabel = "İndir",
            onAction = {
                when {
                    voskModels.supports(dest.code) -> voskModels.download(dest.code)
                    WhisperPack.supports(dest.code) -> WhisperPack.download()
                    else -> OnDevicePacks.download(context, dest.tag)
                }
            }
        )
        PrepRow(
            "Sesli okuma (${dest.name})",
            voiceState(dest),
            actionLabel = "Sesi indir",
            onAction = { speaker.openVoiceDownload() }
        )
        PrepRow(
            "Kamera: tabela, menü",
            camState,
            actionLabel = "İndir",
            onAction = { ocr.download(dest.code) }
        )

        SectionTitle("${me.name} (senin dilin)")
        PrepRow(
            "Konuşmayı anlama (${me.name})",
            voskState(me.code).let { if (it.first == St.MISSING) St.WARN to "Önerilir (yedek, ~35 MB) · telefonun servisi çalışmazsa kullanılır" else it },
            actionLabel = "İndir",
            onAction = { voskModels.download(me.code) }
        )
        PrepRow(
            "Sesli okuma (${me.name})",
            voiceState(me),
            actionLabel = "Sesi indir",
            onAction = { speaker.openVoiceDownload() }
        )

        PrimaryButton(
            text = "Eksikleri indir",
            onClick = { downloadAll() },
            enabled = isOnline,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Filled.Download
        )
        if (!isOnline) {
            Text("İndirmek için internete bağlan.", fontSize = 13.sp, color = K.TipIcon)
        }
        Text(
            "Not: Sesli okuma paketi telefonun kendi ayar ekranından iner; \"Sesi indir\"e basıp oradan indir.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = K.Muted
        )

        SectionTitle("Gerçek test")
        if (isOnline) {
            TipCard(
                title = "Önce uçak modunu aç.",
                body = "Test, yurt dışındaki gibi internetsiz yapılmalı. Telefonun üstten aşağı kaydırıp uçak simgesine dokun, sonra buraya dön."
            )
        }
        OutlineButton(
            text = if (testing) "Deneniyor…" else "Uçak modunda dene",
            onClick = { if (!testing) testRun++ },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Filled.AirplanemodeActive,
            filled = true
        )
        if (testing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = K.Blue)
                Spacer(Modifier.width(10.dp))
                Text("Test ediliyor…", fontSize = 14.sp, color = K.Muted)
            }
        }
        results.forEach { r -> ResultRow(r) }
        if (!testing && results.isNotEmpty()) {
            val failed = results.count { it.ok == false }
            Text(
                if (failed == 0) "Her şey hazır. İyi yolculuklar!"
                else "$failed özellik internetsiz çalışmıyor. Yukarıdan eksikleri indir (internet varken) ve testi tekrarla.",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (failed == 0) K.Green else K.TipIcon
            )
        }
        Spacer(Modifier.size(24.dp))
    }

    if (picking) {
        LanguagePicker(
            title = "Gideceğin ülkenin dili",
            selected = dest.code,
            translator = translator,
            onPick = { lang ->
                saved.setLanguages(me.code, lang.code)
                results.clear()
                picking = false
            },
            onDismiss = { picking = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun PrepRow(title: String, state: Pair<St, String>, actionLabel: String, onAction: () -> Unit) {
    val (st, note) = state
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(K.Card)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StateDot(st)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = K.Ink)
            Text(note, fontSize = 13.sp, lineHeight = 18.sp, color = if (st == St.MISSING) K.TipIcon else K.Muted)
        }
        if (st == St.MISSING) {
            Spacer(Modifier.width(8.dp))
            OutlineButton(text = actionLabel, onClick = onAction, filled = true)
        }
    }
}

@Composable
private fun StateDot(st: St) {
    val (bg, icon) = when (st) {
        St.OK -> K.Green to Icons.Filled.Check
        St.WARN -> K.Orange to Icons.Filled.PriorityHigh
        St.MISSING -> K.TipIcon to Icons.Filled.Close
        St.BUSY -> K.Blue to null
    }
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        } else {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
        }
    }
}

@Composable
private fun ResultRow(r: TestResult) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(K.Card)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StateDot(
            when (r.ok) {
                true -> St.OK
                false -> St.MISSING
                null -> St.WARN
            }
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = K.Ink)
            Text(r.note, fontSize = 13.sp, lineHeight = 18.sp, color = K.Muted)
        }
    }
}
