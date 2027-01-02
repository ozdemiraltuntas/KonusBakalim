package com.ozdemir.konusbakalim.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Videocam
import com.ozdemir.konusbakalim.avatar.Teachers
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozdemir.konusbakalim.data.DAILY_GOAL
import com.ozdemir.konusbakalim.data.Lesson
import com.ozdemir.konusbakalim.data.Progress
import com.ozdemir.konusbakalim.data.Settings
import com.ozdemir.konusbakalim.data.TOPICS
import com.ozdemir.konusbakalim.data.Topic
import com.ozdemir.konusbakalim.data.lessonNumber
import com.ozdemir.konusbakalim.data.lessonsOf
import com.ozdemir.konusbakalim.data.topicOf
import com.ozdemir.konusbakalim.speech.Speaker
import java.time.LocalTime

private fun topicIcon(id: String): ImageVector = when (id) {
    "temel" -> Icons.Filled.AutoStories
    "gunluk" -> Icons.Filled.LocalCafe
    "seyahat" -> Icons.Filled.Flight
    "is" -> Icons.Filled.Work
    "okul" -> Icons.Filled.School
    else -> Icons.Filled.Forum
}

@Composable
fun HomeScreen(
    progress: Progress,
    settings: Settings,
    speaker: Speaker,
    onStart: (Int) -> Unit,
    onBuddy: () -> Unit,
    onTranslator: () -> Unit,
    onTranslatorMode: (Int) -> Unit,
    onChangeProfile: () -> Unit,
    onTravelPrep: () -> Unit,
    themeMode: Int,
    onThemeChange: (Int) -> Unit
) {
    var settingsOpen by remember { mutableStateOf(false) }
    if (settingsOpen) {
        SettingsDialog(
            themeMode = themeMode,
            onThemeChange = onThemeChange,
            settings = settings,
            onChangeProfile = {
                settingsOpen = false
                onChangeProfile()
            },
            onDismiss = { settingsOpen = false }
        )
    }

    val topic = topicOf(settings.topic)
    val lessons = lessonsOf(topic.id)
    val next = progress.nextLesson(topic.id)
    val done = progress.doneCount(topic.id)
    val recommended = settings.recommendedTopic()
    val hour = LocalTime.now().hour
    val hello = when {
        hour < 12 -> "Günaydın"
        hour < 18 -> "İyi günler"
        else -> "İyi akşamlar"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(K.Bg),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Üst kısım: selam + ayarlar + seri
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(hello, fontSize = 14.sp, color = K.Muted, fontWeight = FontWeight.Medium)
                    Text("Merhaba!", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
                }
                IconButton(onClick = { settingsOpen = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Ayarlar", tint = K.Muted)
                }
                Spacer(Modifier.width(4.dp))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(K.OrangeSoft)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = K.TipIcon,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${progress.streak} gün", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = K.OrangeText)
                }
            }
        }

        // Ses motoru uyarısı
        val err = speaker.error
        if (err != null) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(K.OrangeSoft)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = K.TipIcon)
                    Text(err, fontSize = 14.sp, color = K.TipText, lineHeight = 20.sp)
                }
            }
        }

        // Görüntülü konuşma kartı
        item {
            val t = Teachers.current
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.84f)
                    .clip(RoundedCornerShape(30.dp))
                    .clickable(role = Role.Button, onClickLabel = "${t.name} ile konuş", onClick = onBuddy)
            ) {
                Image(
                    painterResource(t.photo),
                    contentDescription = t.name,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60B0F24))))
                        .padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Ready to talk?", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = K.White)
                    PrimaryButton(
                        text = "${t.name} ile görüntülü konuş",
                        onClick = onBuddy,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Filled.Videocam
                    )
                }
            }
        }

        // Ders kartı
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(K.Hero)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Günlük hedef", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = K.White)
                        Text(
                            "${minOf(progress.todayCount, DAILY_GOAL)} / $DAILY_GOAL ders",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = K.White
                        )
                    }
                    ProgressLine(
                        fraction = progress.todayCount.toFloat() / DAILY_GOAL,
                        modifier = Modifier.fillMaxWidth(),
                        color = K.White,
                        track = K.White.copy(alpha = 0.28f)
                    )
                }

                if (next != null) {
                    PrimaryButton(
                        text = if (done == 0) "Derse başla" else "Derse devam et",
                        onClick = { onStart(next.id) },
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight
                    )
                    Text(
                        "Sıradaki: ${topic.title} · Ders ${lessonNumber(next)} · ${next.title}",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp,
                        color = K.White
                    )
                } else {
                    Text(
                        "${topic.title} konusunu bitirdin! Aşağıdan yeni bir konu seç ya da dersleri tekrar et.",
                        fontSize = 14.sp,
                        color = K.White,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        // Cep Çevirmeni: tek dokunuşla doğru bölüme
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Çevirmen", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink, modifier = Modifier.weight(1f))
                    Text(
                        "Tümü ›",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = K.Blue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(role = Role.Button, onClick = onTranslator)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile("Konuşma", Icons.Filled.Forum, Color(0xFF5B5BF0), Modifier.weight(1f)) { onTranslatorMode(1) }
                    QuickTile("Kamera", Icons.Filled.CameraAlt, Color(0xFFFF7A6B), Modifier.weight(1f)) { onTranslatorMode(2) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile("Altyazı", Icons.Filled.Subtitles, Color(0xFF0EA5A0), Modifier.weight(1f)) { onTranslatorMode(3) }
                    QuickTile("Yazı", Icons.Filled.TextFields, Color(0xFFF59E0B), Modifier.weight(1f)) { onTranslatorMode(0) }
                }
            }
        }

        // Yolculuğa hazırlık kısayolu
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(K.Card)
                    .clickable(role = Role.Button, onClick = onTravelPrep)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(K.BlueSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Luggage, contentDescription = null, tint = K.Blue)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Yolculuğa hazırlık", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink)
                    Text("Paketleri indir, uçak modunda dene", fontSize = 13.sp, color = K.Muted)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = K.Muted)
            }
        }

        // Konular
        item {
            Text("Konular", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = K.Ink)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TOPICS.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { t ->
                            TopicCard(
                                topic = t,
                                selected = t.id == topic.id,
                                recommended = t.id == recommended,
                                done = progress.doneCount(t.id),
                                total = lessonsOf(t.id).size,
                                onClick = { settings.selectTopic(t.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Seçili konunun dersleri
        item {
            Text(
                "${topic.title} dersleri",
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = K.Ink,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(lessons, key = { it.id }) { lesson ->
            LessonRow(
                lesson = lesson,
                number = lessonNumber(lesson),
                done = progress.completed.contains(lesson.id),
                unlocked = progress.isUnlocked(lesson.id),
                best = progress.bestScores[lesson.id],
                onClick = { onStart(lesson.id) }
            )
        }

        // Sürüm bilgisi
        item {
            val context = LocalContext.current
            val version = remember {
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
                } catch (_: Exception) {
                    "?"
                }
            }
            Text(
                "Cep Çevirmeni · Sürüm $version · Güncellemeleri kontrol et",
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { com.ozdemir.konusbakalim.update.Updater.check(context, manual = true) }
                    .padding(top = 8.dp, bottom = 8.dp),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = K.Muted
            )
        }
        item { Signature() }
    }
}

/** Geliştirici imzası: ana sayfanın ve Ayarlar'ın en altında. */
@Composable
private fun Signature() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Geliştirici", fontSize = 12.sp, color = K.Muted)
        Text("Özdemir ALTUNTAŞ", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink)
    }
}

@Composable
private fun TopicCard(
    topic: Topic,
    selected: Boolean,
    recommended: Boolean,
    done: Int,
    total: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) K.BlueSoft else K.Card)
            .then(if (selected) Modifier.border(2.dp, K.Blue, RoundedCornerShape(22.dp)) else Modifier)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) K.Blue else K.GreySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(topicIcon(topic.id), contentDescription = null, tint = if (selected) K.White else K.Muted)
            }
            Spacer(Modifier.weight(1f))
            if (recommended) Pill("Senin için", bg = K.OrangeSoft, fg = K.OrangeText)
        }
        Text(topic.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink, maxLines = 1)
        Text(topic.subtitle, fontSize = 12.sp, color = K.Muted, lineHeight = 16.sp, maxLines = 2)
        ProgressLine(fraction = if (total == 0) 0f else done.toFloat() / total, modifier = Modifier.fillMaxWidth())
        Text("$done / $total ders", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = K.Muted)
    }
}

@Composable
private fun LessonRow(
    lesson: Lesson,
    number: Int,
    done: Boolean,
    unlocked: Boolean,
    best: Int?,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(K.Card)
            .clickable(enabled = unlocked, role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.12f)
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(
                    when {
                        done -> K.GreenSoft
                        unlocked -> K.BlueSoft
                        else -> K.GreySoft
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(Icons.Filled.Check, contentDescription = "Tamamlandı", tint = K.Green)
            } else {
                Text(
                    "$number",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = if (unlocked) K.Blue else K.Muted
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                lesson.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (unlocked) K.Ink else K.Muted
            )
            Text(
                when {
                    done && best != null -> "En iyi puan %$best"
                    unlocked -> "${lesson.phrases.size} kalıp · ${Teachers.current.name} ile rol yapma"
                    else -> "Önceki dersi bitirince açılır"
                },
                fontSize = 13.sp,
                color = K.Muted
            )
        }
        Icon(
            if (unlocked) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.Lock,
            contentDescription = if (unlocked) null else "Kilitli",
            tint = K.Muted
        )
    }
}

@Composable
private fun SettingsDialog(
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    settings: Settings,
    onChangeProfile: () -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        THEME_SYSTEM to "Telefona göre (Sistem)",
        THEME_LIGHT to "Açık tema",
        THEME_DARK to "Koyu tema"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        title = { Text("Ayarlar", fontWeight = FontWeight.ExtraBold, color = K.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tema", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = K.Muted)
                options.forEach { (mode, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { onThemeChange(mode) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (mode == themeMode) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (mode == themeMode) K.Blue else K.Muted
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(label, fontSize = 16.sp, color = K.Ink)
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text("Kolaylık", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = K.Muted)
                SwitchRow("Büyük yazı", settings.bigText) { settings.setBig(it) }
                SwitchRow("Yavaş konuşulsun", settings.slowVoice) { settings.setSlow(it) }
                Spacer(Modifier.size(8.dp))
                TextButton(onClick = onChangeProfile) {
                    Text("Profilimi değiştir", fontWeight = FontWeight.Bold)
                }
                Signature()
            }
        },
        containerColor = K.Card
    )
}

@Composable
private fun SwitchRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch) { onChange(!value) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 16.sp, color = K.Ink, modifier = Modifier.weight(1f))
        Switch(
            checked = value,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = K.Blue)
        )
    }
}

/** Ana sayfadaki renkli hızlı çeviri kutusu. */
@Composable
private fun QuickTile(title: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(K.Card)
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = K.Ink, maxLines = 1)
    }
}
