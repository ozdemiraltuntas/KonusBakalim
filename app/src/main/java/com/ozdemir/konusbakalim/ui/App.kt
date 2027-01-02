package com.ozdemir.konusbakalim.ui

import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Videocam
import com.ozdemir.konusbakalim.avatar.AvatarEngine
import com.ozdemir.konusbakalim.avatar.Teachers
import com.ozdemir.konusbakalim.avatar.withTeacher
import com.ozdemir.konusbakalim.buddy.BuddyStore
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import com.ozdemir.konusbakalim.data.LESSONS
import com.ozdemir.konusbakalim.data.Progress
import com.ozdemir.konusbakalim.data.SavedStore
import com.ozdemir.konusbakalim.data.Settings
import com.ozdemir.konusbakalim.data.langOf
import com.ozdemir.konusbakalim.speech.CaptionListener
import com.ozdemir.konusbakalim.speech.Listener
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.speech.VoskCaption
import com.ozdemir.konusbakalim.speech.VoskModels
import com.ozdemir.konusbakalim.translate.OcrModels
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import com.ozdemir.konusbakalim.translate.TextReader

sealed interface Screen {
    data object Home : Screen
    data object Onboarding : Screen
    data object Translate : Screen
    data object Buddy : Screen
    data object Call : Screen
    data object LiveCamera : Screen
    data object TravelPrep : Screen
    data class Captions(val voice: Boolean) : Screen
    data class Learn(val lessonId: Int) : Screen
    data class Talk(val lessonId: Int, val learnScores: List<Int>) : Screen
    data class Result(val lessonId: Int, val score: Int) : Screen
}

@Composable
fun KonusApp(
    speaker: Speaker,
    listener: Listener,
    captions: CaptionListener,
    vosk: VoskCaption,
    voskModels: VoskModels,
    ocr: OcrModels,
    progress: Progress,
    settings: Settings,
    translator: OfflineTranslator,
    reader: TextReader,
    saved: SavedStore,
    avatar: AvatarEngine,
    buddy: BuddyStore,
    themeMode: Int,
    onThemeChange: (Int) -> Unit
) {
    val context = LocalContext.current
    var screen by remember { mutableStateOf<Screen>(if (settings.audience == null) Screen.Onboarding else Screen.Home) }
    var translateMode by remember { mutableIntStateOf(0) }
    var pendingMic by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingMic
        pendingMic = null
        if (granted) {
            action?.invoke()
        } else {
            Toast.makeText(context, "Konuşabilmek için mikrofon izni gerekli.", Toast.LENGTH_LONG).show()
        }
    }

    // Mikrofon izni varsa çalıştır, yoksa önce izin iste
    val withMic: (() -> Unit) -> Unit = { action ->
        if (!listener.isAvailable()) {
            Toast.makeText(
                context,
                "Bu telefonda ses tanıma bulunamadı. Google uygulamasının yüklü ve güncel olduğundan emin ol.",
                Toast.LENGTH_LONG
            ).show()
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            action()
        } else {
            pendingMic = action
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun goTo(target: Screen) {
        speaker.stop()
        listener.cancel()
        captions.stop()
        vosk.stop()
        if (target == Screen.Home) progress.refresh()
        screen = target
    }

    BackHandler(enabled = screen != Screen.Home && screen != Screen.Onboarding) {
        if (screen == Screen.LiveCamera || screen is Screen.Captions || screen == Screen.TravelPrep) goTo(Screen.Translate)
        else if (screen == Screen.Call) goTo(Screen.Buddy)
        else goTo(Screen.Home)
    }

    val left = langOf(saved.left)
    val right = langOf(saved.right)

    // Tam ekran sayfalar (kenardan kenara, üst çubuk dahil)
    if (screen == Screen.LiveCamera) {
        LiveCameraScreen(
            left = left,
            right = right,
            translator = translator,
            speaker = speaker,
            ocr = ocr,
            onSwap = { saved.setLanguages(right.code, left.code) },
            onClose = { goTo(Screen.Translate) }
        )
        return
    }
    if (screen == Screen.Call) {
        CallScreen(
            engine = avatar,
            store = buddy,
            translator = translator,
            onPracticed = { progress.practiced() },
            onClose = { goTo(Screen.Buddy) }
        )
        return
    }
    val cap = screen
    if (cap is Screen.Captions) {
        CaptionScreen(
            from = right,
            to = left,
            translator = translator,
            google = captions,
            vosk = vosk,
            speaker = speaker,
            startWithVoice = cap.voice,
            onSwap = { saved.setLanguages(right.code, left.code) },
            onClose = { goTo(Screen.Translate) }
        )
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(K.Bg)
            .safeDrawingPadding()
    ) {
        when (val s = screen) {
            Screen.Onboarding -> OnboardingScreen(settings = settings, onDone = { goTo(Screen.Home) })
            Screen.TravelPrep -> TravelPrepScreen(
                saved = saved,
                translator = translator,
                voskModels = voskModels,
                ocr = ocr,
                speaker = speaker,
                onBack = { goTo(Screen.Translate) }
            )

            Screen.Home, Screen.Buddy, Screen.Translate -> {
                Column(Modifier.fillMaxSize()) {
                    Crossfade(targetState = s, animationSpec = tween(220), modifier = Modifier.weight(1f), label = "sekme") { tab ->
                      Box(Modifier.fillMaxSize()) {
                        if (tab == Screen.Buddy) {
                            BuddyHomeScreen(
                                engine = avatar,
                                store = buddy,
                                onCall = { withMic { goTo(Screen.Call) } },
                                onOfflineLesson = {
                                    val topic = settings.topic
                                    val l = progress.nextLesson(topic) ?: LESSONS.first { it.topic == topic }
                                    goTo(Screen.Learn(l.id))
                                }
                            )
                        } else if (tab == Screen.Home) {
                            HomeScreen(
                                progress = progress,
                                settings = settings,
                                speaker = speaker,
                                onChangeProfile = { goTo(Screen.Onboarding) },
                                onTravelPrep = { goTo(Screen.TravelPrep) },
                                onStart = { goTo(Screen.Learn(it)) },
                                onBuddy = { goTo(Screen.Buddy) },
                                onTranslator = { goTo(Screen.Translate) },
                                onTranslatorMode = { m ->
                                    translateMode = m
                                    goTo(Screen.Translate)
                                },
                                themeMode = themeMode,
                                onThemeChange = onThemeChange
                            )
                        } else {
                            TranslateScreen(
                                translator = translator,
                                saved = saved,
                                reader = reader,
                                speaker = speaker,
                                listener = listener,
                                withMic = withMic,
                                voskModels = voskModels,
                                mode = translateMode,
                                onModeChange = { translateMode = it },
                                onOpenLiveCamera = { goTo(Screen.LiveCamera) },
                                onOpenCaptions = { voice -> goTo(Screen.Captions(voice)) },
                                onOpenPrep = { goTo(Screen.TravelPrep) }
                            )
                        }
                      }
                    }
                    NavigationBar(
                        modifier = Modifier.clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
                        containerColor = K.Card,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        val colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = K.Blue,
                            selectedTextColor = K.Blue,
                            indicatorColor = K.BlueSoft,
                            unselectedIconColor = K.Muted,
                            unselectedTextColor = K.Muted
                        )
                        NavigationBarItem(
                            selected = s == Screen.Home,
                            onClick = { if (s != Screen.Home) goTo(Screen.Home) },
                            icon = { Icon(Icons.Filled.School, contentDescription = null) },
                            label = { Text("Dersler", fontWeight = FontWeight.Bold) },
                            colors = colors
                        )
                        NavigationBarItem(
                            selected = s == Screen.Buddy,
                            onClick = { if (s != Screen.Buddy) goTo(Screen.Buddy) },
                            icon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                            label = { Text("Arkadaşım", fontWeight = FontWeight.Bold) },
                            colors = colors
                        )
                        NavigationBarItem(
                            selected = s == Screen.Translate,
                            onClick = { if (s != Screen.Translate) goTo(Screen.Translate) },
                            icon = { Icon(Icons.Filled.Translate, contentDescription = null) },
                            label = { Text("Çevirmen", fontWeight = FontWeight.Bold) },
                            colors = colors
                        )
                    }
                }
            }

            is Screen.Learn -> {
                val lesson = LESSONS.first { it.id == s.lessonId }.withTeacher(Teachers.current.name)
                LearnScreen(
                    lesson = lesson,
                    speaker = speaker,
                    listener = listener,
                    withMic = withMic,
                    onClose = { goTo(Screen.Home) },
                    onDone = { scores -> screen = Screen.Talk(lesson.id, scores) },
                    slow = settings.slowVoice
                )
            }

            is Screen.Talk -> {
                val lesson = LESSONS.first { it.id == s.lessonId }.withTeacher(Teachers.current.name)
                TalkScreen(
                    lesson = lesson,
                    speaker = speaker,
                    listener = listener,
                    avatar = avatar,
                    withMic = withMic,
                    onClose = { goTo(Screen.Home) },
                    onDone = { talkScores ->
                        val all = s.learnScores.filter { it >= 0 } + talkScores
                        val avg = if (all.isEmpty()) 0 else all.sum() / all.size
                        progress.complete(lesson.id, avg)
                        screen = Screen.Result(lesson.id, avg)
                    }
                )
            }

            is Screen.Result -> {
                val lesson = LESSONS.first { it.id == s.lessonId }.withTeacher(Teachers.current.name)
                ResultScreen(
                    lesson = lesson,
                    score = s.score,
                    speaker = speaker,
                    onHome = { goTo(Screen.Home) },
                    onNext = { goTo(Screen.Learn(it)) }
                )
            }

            // Tam ekran sayfalar yukarıda çiziliyor
            Screen.LiveCamera, Screen.Call, is Screen.Captions -> Unit
        }
    }
}
