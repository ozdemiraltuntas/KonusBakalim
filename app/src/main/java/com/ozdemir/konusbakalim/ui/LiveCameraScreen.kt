package com.ozdemir.konusbakalim.ui

import android.graphics.Bitmap
import android.graphics.RectF
import android.os.SystemClock
import android.util.Size
import android.widget.Toast
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.ozdemir.konusbakalim.data.Lang
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.translate.CameraMode
import com.ozdemir.konusbakalim.translate.OcrModels
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------------------------------------
// Ortak yarı saydam düğmeler
// ---------------------------------------------------------------------------------------------

/** Görüntünün üstünde duran yarı saydam yuvarlak düğme. */
@Composable
fun GlassButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    Box(
        modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (active) K.Orange.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.38f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = if (active) K.OnAccent else Color.White)
    }
}

/** Yarı saydam yazılı düğme. */
@Composable
fun GlassPill(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    Row(
        modifier
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) K.Orange.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.38f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val c = if (active) K.OnAccent else Color.White
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = c, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Ekran açık kalsın (film, kamera). */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

// ---------------------------------------------------------------------------------------------
// Kamera çevirisi
// ---------------------------------------------------------------------------------------------

private enum class LivePhase { LIVE, WORKING, CAPTURED }

/** Okunan yazı bloğu (ekran koordinatlarında). */
private data class LiveBlock(val text: String, val box: RectF, val lines: Int)

/** İki metnin benzerliği (0..1). */
private fun similarity(a: String, b: String): Float {
    if (a == b) return 1f
    val x = a.lowercase().take(300)
    val y = b.lowercase().take(300)
    val n = x.length
    val m = y.length
    if (n == 0 || m == 0) return 0f
    if (abs(n - m) > max(n, m) / 2) return 0f
    var prev = IntArray(m + 1) { it }
    var cur = IntArray(m + 1)
    for (i in 1..n) {
        cur[0] = i
        for (j in 1..m) {
            val cost = if (x[i - 1] == y[j - 1]) 0 else 1
            cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
        }
        val t = prev
        prev = cur
        cur = t
    }
    return 1f - prev[m].toFloat() / max(n, m)
}

/** Yazıyı kutuya sığdıracak en büyük yazı boyutu (piksel). */
private fun fitFontPx(text: String, w: Float, h: Float): Float {
    var f = min(h, 72f)
    while (f > 10f) {
        val charsPerLine = max(1f, w / (f * 0.54f))
        val lines = ceil(text.length / charsPerLine)
        if (lines * f * 1.18f <= h) return f
        f -= 1f
    }
    return 10f
}

/**
 * Çöp okumaları ayıkla: çok küçük yazılar (sekme başlıkları, simgeler),
 * harf oranı düşük olanlar, tek-iki harflik parçalardan oluşanlar.
 */
private fun cleanBlocks(found: List<LiveBlock>, viewH: Float): List<LiveBlock> = found.filter { b ->
    val letters = b.text.count { it.isLetter() }
    if (letters < 3) return@filter false
    if (letters.toFloat() / b.text.length < 0.55f) return@filter false
    val lineH = b.box.height() / b.lines.coerceAtLeast(1)
    if (lineH < viewH * 0.016f) return@filter false
    val words = b.text.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.size >= 3 && words.count { it.length <= 2 }.toFloat() / words.size > 0.6f) return@filter false
    true
}

private fun iou(a: RectF, b: RectF): Float {
    val l = max(a.left, b.left)
    val t = max(a.top, b.top)
    val r = min(a.right, b.right)
    val bt = min(a.bottom, b.bottom)
    if (r <= l || bt <= t) return 0f
    val inter = (r - l) * (bt - t)
    val union = a.width() * a.height() + b.width() * b.height() - inter
    return if (union <= 0f) 0f else inter / union
}

/** Ekranda takip edilen bir yazı: yeri yumuşak kayar, yazısı ancak emin olunca değişir. */
private class LiveTrack(val id: Int, var box: RectF, var candidate: String) {
    var candCount = 1
    var accepted: String? = null
    var lastSeen = 0L
}

/** Görüntüde görünen bir çeviri (çizim için). */
private data class LiveShown(val id: Int, val box: RectF, val original: String, val translated: String)

/**
 * Canlı takip: her okumada yazıları eski yerleriyle eşleştirir.
 * - Yazı en az [acceptAfter] okumada aynı görünmeden ekrana gelmez / değişmez.
 * - Bir an okunamayan yazı hemen kaybolmaz (1,5 sn bekler).
 * - Kutular titremesin diye yeni yere yumuşakça kayar.
 */
private class LiveTracker {
    private var tracks = ArrayList<LiveTrack>()
    private var nextId = 1

    fun clear() {
        tracks = ArrayList()
    }

    fun update(found: List<LiveBlock>, now: Long, acceptAfter: Int, diag: Float): List<LiveTrack> {
        val next = ArrayList<LiveTrack>()
        val used = BooleanArray(found.size)
        for (t in tracks) {
            var bi = -1
            var bestScore = 0f
            for (i in found.indices) {
                if (used[i]) continue
                val b = found[i]
                val o = iou(t.box, b.box)
                val dist = Math.hypot(
                    (t.box.centerX() - b.box.centerX()).toDouble(),
                    (t.box.centerY() - b.box.centerY()).toDouble()
                ).toFloat() / diag
                val sim = similarity(t.candidate, b.text)
                val score = when {
                    o > 0.25f -> o + sim
                    sim > 0.6f && dist < 0.12f -> sim
                    else -> 0f
                }
                if (score > bestScore) {
                    bestScore = score
                    bi = i
                }
            }
            if (bi >= 0) {
                used[bi] = true
                val b = found[bi]
                val jump = Math.hypot(
                    (t.box.centerX() - b.box.centerX()).toDouble(),
                    (t.box.centerY() - b.box.centerY()).toDouble()
                ).toFloat() / diag
                t.box = if (jump > 0.2f) RectF(b.box) else RectF(
                    t.box.left + (b.box.left - t.box.left) * 0.45f,
                    t.box.top + (b.box.top - t.box.top) * 0.45f,
                    t.box.right + (b.box.right - t.box.right) * 0.45f,
                    t.box.bottom + (b.box.bottom - t.box.bottom) * 0.45f
                )
                if (similarity(b.text, t.candidate) >= 0.88f) {
                    t.candCount++
                    // Daha uzun (daha eksiksiz) okumayı tercih et
                    if (b.text.length > t.candidate.length) t.candidate = b.text
                } else {
                    t.candidate = b.text
                    t.candCount = 1
                }
                val acc = t.accepted
                if (t.candCount >= acceptAfter && (acc == null || similarity(t.candidate, acc) < 0.88f)) {
                    t.accepted = t.candidate
                }
                t.lastSeen = now
                next.add(t)
            } else if (now - t.lastSeen < 1500) {
                next.add(t)
            }
        }
        for (i in found.indices) {
            if (used[i]) continue
            val t = LiveTrack(nextId++, RectF(found[i].box), found[i].text)
            t.lastSeen = now
            if (acceptAfter <= 1) t.accepted = t.candidate
            next.add(t)
        }
        tracks = next
        return next
    }
}

/**
 * Kamera çevirisi (Google Translate canlı kamera gibi):
 * - Kamerayı yazıya tut: çeviri yazının tam üstüne gelir ve sabit durur.
 * - Yazı ancak birkaç kez aynı okununca gösterilir; titreme ve saçma çeviri olmaz.
 * - Ortadaki düğme: görüntüyü dondur, altta bütün çeviriler liste halinde.
 */
@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Suppress("DEPRECATION")
@Composable
fun LiveCameraScreen(
    left: Lang,
    right: Lang,
    translator: OfflineTranslator,
    speaker: Speaker,
    ocr: OcrModels,
    onSwap: () -> Unit,
    onClose: () -> Unit
) {
    val mode = OcrModels.modeOf(right.code)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    KeepScreenOn()

    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val controller = remember { LifecycleCameraController(context) }
    val tracker = remember { LiveTracker() }
    val cache = remember { HashMap<String, String>() }
    val pending = remember { HashSet<String>() }

    var phase by remember { mutableStateOf(LivePhase.LIVE) }
    var tracks by remember { mutableStateOf<List<LiveTrack>>(emptyList()) }
    var cacheVersion by remember { mutableIntStateOf(0) }
    var torch by remember { mutableStateOf(false) }

    var still by remember { mutableStateOf<Bitmap?>(null) }
    var blocks by remember { mutableStateOf<List<LiveBlock>>(emptyList()) }
    var translated by remember { mutableStateOf<List<String>>(emptyList()) }
    var showOriginal by remember { mutableStateOf(false) }
    var showList by remember { mutableStateOf(true) }

    val phaseNow by rememberUpdatedState(phase)
    val ready = translator.isReady(left.code) && translator.isReady(right.code)
    val readyNow by rememberUpdatedState(ready)
    val fromNow by rememberUpdatedState(right.code)
    val toNow by rememberUpdatedState(left.code)
    val tessReady = mode == CameraMode.TESSERACT && ocr.isInstalled(right.code)
    val modeNow by rememberUpdatedState(mode)

    /** Kabul edilen yazıların çevirisini iste (her yazı bir kez çevrilir). */
    fun requestTranslations(list: List<LiveTrack>) {
        if (!readyNow) return
        for (t in list) {
            val a = t.accepted ?: continue
            if (cache.containsKey(a) || pending.contains(a)) continue
            pending.add(a)
            val from = fromNow
            val to = toNow
            translator.translate(
                a, from, to,
                onResult = { r ->
                    pending.remove(a)
                    if (from == fromNow && to == toNow) {
                        cache[a] = r
                        cacheVersion++
                    }
                },
                onError = { pending.remove(a) }
            )
        }
    }

    fun onFound(raw: List<LiveBlock>, acceptAfter: Int) {
        if (phaseNow != LivePhase.LIVE) return
        val vw = previewView.width.toFloat()
        val vh = previewView.height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        val clean = cleanBlocks(raw, vh)
        val diag = Math.hypot(vw.toDouble(), vh.toDouble()).toFloat()
        val list = tracker.update(clean, SystemClock.elapsedRealtime(), acceptAfter, diag)
        tracks = ArrayList(list)
        requestTranslations(list)
    }

    // Donmuş görüntüyü okuyup çevir (canlıda hiç çeviri yoksa)
    fun showFound(found: List<LiveBlock>) {
        if (found.isEmpty()) {
            Toast.makeText(context, "Yazı bulunamadı. Biraz daha yaklaş ve sabit tut.", Toast.LENGTH_SHORT).show()
            still = null
            phase = LivePhase.LIVE
            return
        }
        blocks = found
        if (!ready) {
            translated = found.map { it.text }
            phase = LivePhase.CAPTURED
            return
        }
        translator.translateAll(
            found.map { it.text }, right.code, left.code,
            onResult = { list ->
                translated = list
                phase = LivePhase.CAPTURED
            },
            onError = { e ->
                Toast.makeText(context, e, Toast.LENGTH_SHORT).show()
                translated = found.map { it.text }
                phase = LivePhase.CAPTURED
            }
        )
    }

    fun sortReading(list: List<LiveBlock>): List<LiveBlock> =
        list.sortedWith(compareBy<LiveBlock>({ (it.box.top / 40f).toInt() }, { it.box.left }))

    /** Ortadaki düğme: görüntüyü dondur. */
    fun freeze() {
        if (phase != LivePhase.LIVE) return
        if (mode == CameraMode.NONE) {
            Toast.makeText(context, "${right.name} yazısını kamera okuyamıyor.", Toast.LENGTH_SHORT).show()
            return
        }
        if (mode == CameraMode.TESSERACT && !tessReady) {
            Toast.makeText(context, "${right.name} kamera paketi yok. Yolculuğa hazırlık ekranından indir.", Toast.LENGTH_LONG).show()
            return
        }
        val bmp = previewView.bitmap ?: return
        // Canlıda çevrilmiş yazılar varsa onları dondur (anında)
        val live = tracks.mapNotNull { t ->
            val a = t.accepted ?: return@mapNotNull null
            val tr = cache[a] ?: return@mapNotNull null
            LiveBlock(a, RectF(t.box), 1) to tr
        }
        if (live.isNotEmpty()) {
            val sorted = live.sortedWith(compareBy({ (it.first.box.top / 40f).toInt() }, { it.first.box.left }))
            still = bmp
            blocks = sorted.map { it.first }
            translated = sorted.map { it.second }
            phase = LivePhase.CAPTURED
            return
        }
        phase = LivePhase.WORKING
        still = bmp
        if (mode == CameraMode.TESSERACT) {
            val code = right.code
            Thread {
                val result = try {
                    ocr.read(bmp, code).map { (t, r) -> LiveBlock(t, RectF(r), 1) }
                } catch (_: Throwable) {
                    null
                }
                previewView.post {
                    if (result == null) {
                        Toast.makeText(context, "Yazı okunamadı, tekrar dene.", Toast.LENGTH_SHORT).show()
                        still = null
                        phase = LivePhase.LIVE
                    } else {
                        showFound(sortReading(cleanBlocks(result, bmp.height.toFloat())))
                    }
                }
            }.start()
            return
        }
        recognizer.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { text ->
                val found = text.textBlocks.mapNotNull { b ->
                    val r = b.boundingBox ?: return@mapNotNull null
                    val t = b.lines.joinToString(" ") { it.text }.trim()
                    LiveBlock(t, RectF(r), b.lines.size.coerceAtLeast(1))
                }
                showFound(sortReading(cleanBlocks(found, bmp.height.toFloat())))
            }
            .addOnFailureListener {
                still = null
                phase = LivePhase.LIVE
            }
    }

    fun resume() {
        speaker.stop()
        still = null
        blocks = emptyList()
        translated = emptyList()
        showOriginal = false
        tracker.clear()
        tracks = emptyList()
        phase = LivePhase.LIVE
    }

    // Kamera + canlı okuma (Latin harfli diller: İngilizce, Almanca, Fransızca…)
    DisposableEffect(lifecycleOwner) {
        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        try {
            controller.setImageAnalysisTargetSize(CameraController.OutputSize(Size(1080, 1440)))
        } catch (_: Exception) {
        }

        var last = 0L
        var busy = false
        controller.setImageAnalysisAnalyzer(ContextCompat.getMainExecutor(context)) { proxy ->
            val media = proxy.image
            val now = SystemClock.elapsedRealtime()
            if (media == null || busy || phaseNow != LivePhase.LIVE || modeNow != CameraMode.LATIN || now - last < 200) {
                proxy.close()
                return@setImageAnalysisAnalyzer
            }
            last = now
            busy = true
            val rot = proxy.imageInfo.rotationDegrees
            val upW = if (rot == 90 || rot == 270) proxy.height else proxy.width
            val upH = if (rot == 90 || rot == 270) proxy.width else proxy.height
            recognizer.process(InputImage.fromMediaImage(media, rot))
                .addOnSuccessListener { text ->
                    try {
                        val vw = previewView.width.toFloat()
                        val vh = previewView.height.toFloat()
                        if (vw <= 0f || vh <= 0f) return@addOnSuccessListener
                        val scale = max(vw / upW, vh / upH)
                        val dx = (vw - upW * scale) / 2f
                        val dy = (vh - upH * scale) / 2f
                        val found = text.textBlocks.mapNotNull { b ->
                            val r = b.boundingBox ?: return@mapNotNull null
                            val t = b.lines.joinToString(" ") { it.text }.trim()
                            LiveBlock(
                                t,
                                RectF(r.left * scale + dx, r.top * scale + dy, r.right * scale + dx, r.bottom * scale + dy),
                                b.lines.size.coerceAtLeast(1)
                            )
                        }
                        onFound(found, 2)
                    } catch (_: Exception) {
                    }
                }
                .addOnCompleteListener {
                    busy = false
                    proxy.close()
                }
        }
        controller.bindToLifecycle(lifecycleOwner)
        previewView.setController(controller)

        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            recognizer.close()
            speaker.stop()
        }
    }

    // Canlı okuma (Yunanca, Rusça, Arapça…: Tesseract, arka planda sürekli)
    LaunchedEffect(phase, tessReady, right.code) {
        if (phase != LivePhase.LIVE || !tessReady) return@LaunchedEffect
        val code = right.code
        while (true) {
            delay(250)
            if (phaseNow != LivePhase.LIVE) break
            val bmp = previewView.bitmap ?: continue
            val found = withContext(Dispatchers.Default) {
                try {
                    ocr.read(bmp, code).map { (t, r) -> LiveBlock(t, RectF(r), 1) }
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            onFound(found, 1)
        }
    }

    LaunchedEffect(torch) {
        try {
            controller.enableTorch(torch)
        } catch (_: Exception) {
        }
    }

    // Dil değişirse: canlı önbelleği boşalt, donmuşu yeniden çevir
    LaunchedEffect(left.code, right.code) {
        cache.clear()
        pending.clear()
        cacheVersion++
        tracker.clear()
        tracks = emptyList()
        if (phase == LivePhase.CAPTURED && blocks.isNotEmpty() && ready) {
            translator.translateAll(
                blocks.map { it.text }, right.code, left.code,
                onResult = { translated = it },
                onError = {}
            )
        }
    }

    // Ekranda gösterilecek canlı çeviriler
    val cv = cacheVersion
    val shown: List<LiveShown> = if (cv >= 0 && phase == LivePhase.LIVE) {
        tracks.mapNotNull { t ->
            val a = t.accepted ?: return@mapNotNull null
            val tr = cache[a] ?: return@mapNotNull null
            LiveShown(t.id, RectF(t.box), a, tr)
        }
    } else emptyList()

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // CANLI: çeviri yazının üstünde
        if (phase == LivePhase.LIVE) {
            // Henüz çevrilmemiş yazıların yerini ince çerçeveyle göster
            Canvas(Modifier.fillMaxSize()) {
                tracks.forEach { t ->
                    val a = t.accepted
                    if (a == null || !cache.containsKey(a)) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.55f),
                            topLeft = Offset(t.box.left - 4f, t.box.top - 4f),
                            size = androidx.compose.ui.geometry.Size(t.box.width() + 8f, t.box.height() + 8f),
                            cornerRadius = CornerRadius(12f, 12f),
                            style = Stroke(width = 3f)
                        )
                    }
                }
            }
            shown.forEach { s -> LiveOverlay(s.box, s.translated, density) }
        }

        // DONMUŞ: fotoğraf + üstüne sığdırılmış çeviri
        val bmp = still
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Çevrilen görüntü",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (phase == LivePhase.CAPTURED && !showOriginal && translated.size == blocks.size) {
            blocks.forEachIndexed { i, b -> LiveOverlay(b.box, translated[i], density) }
        }

        if (phase == LivePhase.WORKING) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = K.Orange)
                Text("Çevriliyor…", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Üst saydam çubuk
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                GlassButton(Icons.Filled.Close, "Kapat", onClose)
                Spacer(Modifier.weight(1f))
                GlassPill("${right.name} → ${left.name}", Icons.Filled.SwapHoriz, onSwap)
                Spacer(Modifier.weight(1f))
                if (phase == LivePhase.LIVE) {
                    GlassButton(
                        if (torch) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        if (torch) "Flaşı kapat" else "Flaşı aç",
                        { torch = !torch },
                        active = torch
                    )
                } else {
                    GlassButton(Icons.Filled.Refresh, "Canlıya dön", { resume() })
                }
            }
            if (phase == LivePhase.CAPTURED) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    GlassPill("Canlıya dön", Icons.Filled.Refresh, { resume() }, active = true)
                    GlassPill(
                        if (showOriginal) "Çeviri" else "Orijinal",
                        if (showOriginal) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        { showOriginal = !showOriginal }
                    )
                    GlassButton(Icons.AutoMirrored.Filled.List, "Liste", { showList = !showList }, active = showList)
                }
            }
            if (!ready) {
                Text(
                    "Çeviri için önce Çevirmen ekranından dil paketlerini indir.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(K.Orange.copy(alpha = 0.92f))
                        .padding(10.dp),
                    color = K.OnAccent,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
            val camWarn = when {
                mode == CameraMode.NONE -> "${right.name} yazısını kamera henüz okuyamıyor."
                mode == CameraMode.TESSERACT && !tessReady ->
                    "${right.name} kamera paketi yok. Yolculuğa hazırlık ekranından indir (internet varken)."
                else -> null
            }
            if (camWarn != null) {
                Text(
                    camWarn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(K.Orange.copy(alpha = 0.92f))
                        .padding(10.dp),
                    color = K.OnAccent,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // CANLI: alttaki dondur düğmesi
        if (phase == LivePhase.LIVE) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    when {
                        tracks.isEmpty() -> "Kamerayı yazıya tut"
                        shown.isEmpty() -> "Okunuyor… sabit tut"
                        else -> "Okumak için dondur ▼"
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(K.Orange)
                        .clickable(role = Role.Button, onClickLabel = "Dondur") { freeze() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PauseCircle, contentDescription = "Dondur", tint = K.OnAccent, modifier = Modifier.size(36.dp))
                }
            }
        }

        // DONMUŞ: altta okunur liste (yukarıdan aşağı okuma sırasıyla)
        if (phase == LivePhase.CAPTURED && showList && blocks.isNotEmpty()) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.42f)
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(K.Card)
                    .navigationBarsPadding()
            ) {
                Text(
                    "Çeviriler (${blocks.size})",
                    modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = K.Muted
                )
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(blocks) { i, b ->
                        val tr = translated.getOrNull(i) ?: ""
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(tr, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = K.Ink)
                                Text(b.text, fontSize = 14.sp, lineHeight = 19.sp, color = K.Muted)
                            }
                            IconButton(onClick = { speaker.speak(tr, false, left.locale) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Çeviriyi dinle", tint = K.Blue)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Yazının üstüne sığdırılmış çeviri kutusu. */
@Composable
private fun LiveOverlay(box: RectF, text: String, density: androidx.compose.ui.unit.Density) {
    val w = max(box.width(), 24f)
    val h = max(box.height(), 18f)
    val fontPx = fitFontPx(text, w - 6f, h - 4f)
    Box(
        Modifier
            .offset { IntOffset(box.left.toInt(), box.top.toInt()) }
            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.95f))
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text,
            fontSize = with(density) { fontPx.toSp() },
            lineHeight = with(density) { (fontPx * 1.15f).toSp() },
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1A1A1A),
            overflow = TextOverflow.Clip
        )
    }
}
