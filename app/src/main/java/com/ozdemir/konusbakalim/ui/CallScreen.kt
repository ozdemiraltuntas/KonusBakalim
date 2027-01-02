package com.ozdemir.konusbakalim.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.ComponentActivity
import com.ozdemir.konusbakalim.avatar.AvatarEngine
import com.ozdemir.konusbakalim.avatar.AvatarView
import com.ozdemir.konusbakalim.avatar.Teachers
import com.ozdemir.konusbakalim.buddy.BuddyCall
import com.ozdemir.konusbakalim.buddy.BuddyStore
import com.ozdemir.konusbakalim.buddy.CallState
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import kotlinx.coroutines.delay

/** Tam ekran görüntülü konuşma. */
@Composable
fun CallScreen(
    engine: AvatarEngine,
    store: BuddyStore,
    translator: OfflineTranslator,
    onPracticed: () -> Unit,
    onClose: () -> Unit
) {
    val t = Teachers.current
    val activity = LocalContext.current as? ComponentActivity
    val call = remember { BuddyCall(engine, store, t, translator) }
    var showTr by remember { mutableStateOf(true) }
    val installed = remember { engine.isInstalled(t) }

    // Önce görüntü açılsın, sonra arama başlasın (en fazla 12 saniye bekle)
    LaunchedEffect(Unit) {
        var waited = 0
        while (installed && !engine.ready && engine.problem == null && waited < 12000) {
            delay(100)
            waited += 100
        }
        call.start()
    }
    DisposableEffect(Unit) {
        (activity as? Activity)?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) call.end() }
        activity?.lifecycle?.addObserver(obs)
        onDispose {
            activity?.lifecycle?.removeObserver(obs)
            (activity as? Activity)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (call.userLines >= 3) onPracticed()
            call.end()
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F24))) {
        AvatarView(t, engine, Modifier.fillMaxSize())

        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent)))
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Glass("Türkçe yazı: ${if (showTr) "açık" else "kapalı"}") { showTr = !showTr }
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xB3000000), Color(0xE6000000))))
                .safeDrawingPadding()
                .padding(start = 18.dp, end = 18.dp, top = 40.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.fillMaxWidth()) {
                    Text(t.name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = K.White)
                    Text(
                        when (call.state) {
                            CallState.CONNECTING -> "Bağlanıyor…"
                            CallState.THINKING -> "Düşünüyor…"
                            CallState.SPEAKING -> "Konuşuyor"
                            CallState.LISTENING -> if (call.muted) "Mikrofon kapalı" else "Seni dinliyor, konuş"
                            CallState.ENDED -> "Konuşma bitti"
                        },
                        fontSize = 15.sp, color = K.White
                    )
                }
            if (call.state == CallState.ENDED) {
                Ended(call, onClose)
            } else {
                Live(call, showTr, onClose)
            }
        }
    }
}

@Composable
private fun Live(call: BuddyCall, showTr: Boolean, onClose: () -> Unit) {
    // Son düzeltme: 15 saniye görünür
    var shown by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(call.corrections.size) {
        if (call.corrections.isNotEmpty()) {
            shown = call.corrections.lastIndex
            delay(15000)
            shown = null
        }
    }
    shown?.let { i -> call.corrections.getOrNull(i) }?.let { CorrectionCard(it.said, it.correct, it.why) }

    val scroll = rememberScrollState()
    val recent = call.lines.takeLast(2)
    LaunchedEffect(recent.lastOrNull()?.text?.length, recent.lastOrNull()?.tr) { scroll.animateScrollTo(scroll.maxValue) }
    Column(
        Modifier.fillMaxWidth().heightIn(max = 190.dp).animateContentSize().verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        recent.forEach { l ->
            Column(Modifier.fillMaxWidth()) {
                Text(
                    l.text.trim(),
                    fontSize = if (l.fromUser) 16.sp else 20.sp,
                    lineHeight = if (l.fromUser) 22.sp else 27.sp,
                    fontWeight = if (l.fromUser) FontWeight.Medium else FontWeight.Bold,
                    color = if (l.fromUser) Color(0xFFFFD2BD) else K.White,
                    textAlign = if (l.fromUser) TextAlign.End else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showTr && l.tr != null) Text(l.tr, fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFFD5D9F2))
            }
        }
    }

    // Ses düzeyi: konuşurken duyulduğunu gör
    Box(Modifier.fillMaxWidth().clip(CircleShape).background(Color(0x33FFFFFF))) {
        Box(Modifier.fillMaxWidth(if (call.state == CallState.LISTENING) call.level.coerceAtLeast(0.02f) else 0.02f).heightIn(min = 5.dp).background(K.Orange))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Glass("Anlamadım", Modifier.weight(1f)) { call.help() }
        Glass("Ne diyeyim?", Modifier.weight(1f)) { call.hint() }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        CallButton(if (call.muted) Icons.Filled.MicOff else Icons.Filled.Mic, if (call.muted) "Mikrofonu aç" else "Mikrofonu kapat", Color(0x40FFFFFF), Modifier.weight(1f)) { call.toggleMute() }
        CallButton(Icons.Filled.CallEnd, "Konuşmayı bitir", Color(0xFFE5484D), Modifier.weight(1f)) {
            if (call.userLines == 0) onClose() else call.end()
        }
        CallButton(Icons.Filled.PanTool, "Sözünü kes, sıra bende", if (call.state == CallState.SPEAKING) K.Blue else Color(0x26FFFFFF), Modifier.weight(1f)) { call.interrupt() }
    }
}

@Composable
private fun Ended(call: BuddyCall, onClose: () -> Unit) {
    val e = call.error
    if (e != null) {
        Text(e, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = K.White)
    } else {
        Text("Bugün ${call.userLines} kez konuştun", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = K.White)
        Text("Bir dahaki sefere buradan devam ederiz.", fontSize = 15.sp, color = K.White)
    }
    if (call.corrections.isNotEmpty()) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.45f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) { call.corrections.forEach { CorrectionCard(it.said, it.correct, it.why) } }
    }
    PrimaryButton("Tamam", onClose, Modifier.fillMaxWidth())
}

@Composable
private fun Glass(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x59101430))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = K.White, textAlign = TextAlign.Center) }
}

@Composable
private fun CallButton(icon: ImageVector, label: String, bg: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth(0.58f)
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(bg)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = label, tint = K.White, modifier = Modifier.fillMaxSize(0.42f)) }
    }
}
