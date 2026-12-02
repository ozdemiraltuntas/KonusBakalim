package com.ozdemir.konusbakalim.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.ozdemir.konusbakalim.data.Lang
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import com.ozdemir.konusbakalim.translate.TextBlock
import com.ozdemir.konusbakalim.translate.TextReader
import java.io.File

/**
 * Kamera bölümü.
 * Canlı: kamerayı yazıya tut, çeviri anında üstünde görünür.
 * Fotoğraf: fotoğraf çek ya da galeriden seç, yazılar çevrilir.
 * Yön: karşı dil (sağ) → senin dilin (sol).
 */
@Composable
fun CameraPane(
    left: Lang,
    right: Lang,
    translator: OfflineTranslator,
    reader: TextReader,
    speaker: Speaker,
    onOpenLive: () -> Unit
) {
    val context = LocalContext.current
    var live by remember { mutableStateOf(true) }
    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var openAfterPermission by remember { mutableStateOf(false) }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
        if (!granted) {
            Toast.makeText(context, "Kamera izni gerekli.", Toast.LENGTH_LONG).show()
        } else if (openAfterPermission) {
            onOpenLive()
        }
        openAfterPermission = false
    }
    val ready = translator.isReady(left.code) && translator.isReady(right.code)

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Canlı / Fotoğraf seçimi
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(K.Card)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SubTab("Canlı çeviri", live, Modifier.weight(1f)) { live = true }
            SubTab("Fotoğraf", !live, Modifier.weight(1f)) { live = false }
        }

        Text(
            "${right.name} → ${left.name}",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = K.Muted
        )
        if (!right.cameraOk) {
            TipCard(
                title = "Not:",
                body = if (com.ozdemir.konusbakalim.translate.OcrModels.TESS.containsKey(right.code))
                    "${right.name} yazısı için \"Canlı çeviri\" kullan; önce Yolculuğa hazırlık ekranından ${right.name} kamera paketini indir. Fotoğraf modu şimdilik sadece Latin alfabesini okur."
                else
                    "${right.name} yazısını kamera henüz okuyamıyor. Yazı ya da Konuşma bölümünü kullan."
            )
        }

        Box(Modifier.weight(1f)) {
            when {
                live -> LiveStartCard(right, left, ready) {
                    if (hasCamera) {
                        onOpenLive()
                    } else {
                        openAfterPermission = true
                        cameraPermission.launch(Manifest.permission.CAMERA)
                    }
                }
                else -> PhotoPane(
                    left, right, translator, reader, speaker, hasCamera,
                    askCamera = { cameraPermission.launch(Manifest.permission.CAMERA) }
                )
            }
        }
    }
}

@Composable
private fun SubTab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) K.UserBubble else K.Card)
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (selected) K.White else K.Muted)
    }
}

/** Canlı çeviri başlatma kartı (canlı çeviri tam ekran açılır). */
@Composable
private fun LiveStartCard(from: Lang, to: Lang, ready: Boolean, onStart: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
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
            Text("Canlı kamera çevirisi", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
            Text(
                "Kamerayı menüye, tabelaya ya da etikete tut. ${from.name} yazılar anında ${to.name} olarak üstüne yazılır. " +
                    "Ekran tam boy açılır, düğmeler üstte şeffaf durur.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = K.Muted
            )
            PrimaryButton(
                text = "Kamerayı aç",
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.CameraAlt
            )
            if (!ready) {
                Text("Çeviri için önce yukarıdan dil paketlerini indir.", fontSize = 13.sp, color = K.TipIcon)
            }
        }
    }
}

/** Fotoğraf modu: çek ya da galeriden seç. */
@Composable
private fun PhotoPane(
    left: Lang,
    right: Lang,
    translator: OfflineTranslator,
    reader: TextReader,
    speaker: Speaker,
    hasCamera: Boolean,
    askCamera: () -> Unit
) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var blocks by remember { mutableStateOf<List<TextBlock>>(emptyList()) }
    var translated by remember { mutableStateOf<List<String>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var showOriginal by remember { mutableStateOf(false) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    val ready = translator.isReady(left.code) && translator.isReady(right.code)

    fun process(uri: Uri) {
        busy = true
        status = "Yazılar okunuyor…"
        blocks = emptyList()
        translated = emptyList()
        val bmp = reader.loadBitmap(context, uri)
        if (bmp == null) {
            busy = false
            status = "Fotoğraf açılamadı."
            return
        }
        bitmap = bmp
        reader.read(
            bmp,
            onResult = { found ->
                blocks = found
                if (found.isEmpty()) {
                    busy = false
                    status = "Fotoğrafta yazı bulunamadı. Yazıya daha yakından ve net çek."
                }
            },
            onError = { e ->
                busy = false
                status = e
            }
        )
    }

    LaunchedEffect(blocks, left.code, right.code, ready) {
        if (blocks.isEmpty()) return@LaunchedEffect
        if (!ready) {
            busy = false
            status = "Çeviri için önce dil paketlerini indir."
            return@LaunchedEffect
        }
        busy = true
        status = "Çevriliyor…"
        translator.translateAll(
            blocks.map { it.text }, right.code, left.code,
            onResult = { list ->
                translated = list
                busy = false
                status = null
            },
            onError = { e ->
                busy = false
                status = e
            }
        )
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingUri
        if (ok && uri != null) process(uri)
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) process(uri)
    }

    fun openCamera() {
        if (!hasCamera) {
            askCamera()
            return
        }
        try {
            val dir = File(context.cacheDir, "images").apply { mkdirs() }
            val file = File(dir, "foto_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            pendingUri = uri
            takePicture.launch(uri)
        } catch (_: Exception) {
            Toast.makeText(context, "Kamera açılamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row {
            OutlineButton(
                text = "Fotoğraf çek",
                onClick = { openCamera() },
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.CameraAlt,
                filled = true
            )
            Spacer(Modifier.width(10.dp))
            OutlineButton(
                text = "Galeriden",
                onClick = {
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.PhotoLibrary
            )
        }

        val st = status
        if (st != null) {
            Text(st, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (busy) K.Blue else K.TipIcon)
        }

        val bmp = bitmap
        if (bmp == null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(K.Card)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Menü, tabela, etiket…", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
                Text(
                    "Yazının fotoğrafını çek ya da galeriden seç. Yazılar okunur, çevrilir ve resmin üstüne yazılır.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = K.Muted
                )
            }
        } else {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Switch, onClickLabel = "Orijinal / çeviri") { showOriginal = !showOriginal }
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Fotoğraf",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                val density = LocalDensity.current
                val scale = constraints.maxWidth.toFloat() / bmp.width
                if (!showOriginal && translated.size == blocks.size) {
                    blocks.forEachIndexed { i, b ->
                        val w = b.box.width() * scale
                        val h = b.box.height() * scale
                        val fontPx = (h / b.lines) * 0.62f
                        Box(
                            Modifier
                                .offset { IntOffset((b.box.left * scale).toInt(), (b.box.top * scale).toInt()) }
                                .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                                .background(K.White.copy(alpha = 0.92f))
                                .padding(1.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                translated[i],
                                fontSize = with(density) { fontPx.coerceAtLeast(8f).toSp() },
                                lineHeight = with(density) { (fontPx * 1.15f).coerceAtLeast(9f).toSp() },
                                fontWeight = FontWeight.SemiBold,
                                color = K.OnAccent,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
            Text(
                if (showOriginal) "Orijinal gösteriliyor · çeviri için resme dokun" else "Orijinali görmek için resme dokun",
                fontSize = 12.sp,
                color = K.Muted
            )

            if (translated.size == blocks.size && blocks.isNotEmpty()) {
                Text("Okunan yazılar", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
                blocks.forEachIndexed { i, b ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(K.Card)
                            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(b.text, fontSize = 13.sp, color = K.Muted)
                            Text(translated[i], fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink)
                        }
                        IconButton(onClick = { speaker.speak(b.text, false, right.locale) }) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "${right.name} oku",
                                tint = K.Muted
                            )
                        }
                    }
                }
            }
        }
    }
}
