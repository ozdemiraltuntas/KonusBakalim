package com.ozdemir.konusbakalim

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ozdemir.konusbakalim.data.Progress
import com.ozdemir.konusbakalim.avatar.AvatarEngine
import com.ozdemir.konusbakalim.avatar.Teachers
import com.ozdemir.konusbakalim.buddy.BuddyStore
import com.ozdemir.konusbakalim.data.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.ozdemir.konusbakalim.data.SavedStore
import com.ozdemir.konusbakalim.speech.CaptionListener
import com.ozdemir.konusbakalim.speech.Listener
import com.ozdemir.konusbakalim.speech.RecognizerPicker
import com.ozdemir.konusbakalim.speech.Speaker
import com.ozdemir.konusbakalim.speech.VoskCaption
import com.ozdemir.konusbakalim.speech.VoskModels
import com.ozdemir.konusbakalim.speech.WhisperPack
import com.ozdemir.konusbakalim.translate.OcrModels
import com.ozdemir.konusbakalim.translate.OfflineTranslator
import com.ozdemir.konusbakalim.translate.TextReader
import com.ozdemir.konusbakalim.ui.CrashDialog
import com.ozdemir.konusbakalim.update.UpdateDialog
import com.ozdemir.konusbakalim.ui.KonusApp
import com.ozdemir.konusbakalim.ui.KonusTheme
import com.ozdemir.konusbakalim.ui.THEME_SYSTEM
import com.ozdemir.konusbakalim.ui.isAppDark

class MainActivity : ComponentActivity() {

    private lateinit var speaker: Speaker
    private lateinit var listener: Listener
    private lateinit var captions: CaptionListener
    private lateinit var voskModels: VoskModels
    private lateinit var vosk: VoskCaption
    private lateinit var progress: Progress
    private lateinit var settings: Settings
    private lateinit var translator: OfflineTranslator
    private lateinit var ocr: OcrModels
    private lateinit var reader: TextReader
    private lateinit var saved: SavedStore
    private lateinit var avatar: AvatarEngine
    private lateinit var buddy: BuddyStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        RecognizerPicker.init(this)
        WhisperPack.init(this)
        val lastCrash = CrashReporter.takeLast(this)
        enableEdgeToEdge()

        speaker = Speaker(this)
        voskModels = VoskModels(this)
        listener = Listener(this, voskModels)
        captions = CaptionListener(this)
        vosk = VoskCaption(voskModels)
        progress = Progress(this)
        settings = Settings(this)
        translator = OfflineTranslator()
        ocr = OcrModels(this)
        reader = TextReader()
        saved = SavedStore(this)
        Teachers.init(this)
        avatar = AvatarEngine(applicationContext)
        buddy = BuddyStore(this)

        val prefs = getSharedPreferences("konus_ayar", MODE_PRIVATE)

        setContent {
            var themeMode by remember { mutableIntStateOf(prefs.getInt("theme", THEME_SYSTEM)) }
            val dark = isAppDark(themeMode)

            // Üst çubuktaki saat/pil simgelerinin rengi temaya uysun
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            // Büyük yazı ayarı: bütün yazıları %18 büyüt
            val base = LocalDensity.current
            val scaled = Density(base.density, base.fontScale * (if (settings.bigText) 1.18f else 1f))

            KonusTheme(darkTheme = dark) {
              CompositionLocalProvider(LocalDensity provides scaled) {
                KonusApp(
                    speaker = speaker,
                    listener = listener,
                    captions = captions,
                    vosk = vosk,
                    voskModels = voskModels,
                    ocr = ocr,
                    progress = progress,
                    settings = settings,
                    translator = translator,
                    reader = reader,
                    saved = saved,
                    avatar = avatar,
                    buddy = buddy,
                    themeMode = themeMode,
                    onThemeChange = { mode ->
                        themeMode = mode
                        prefs.edit().putInt("theme", mode).apply()
                    }
                )
                CrashDialog(lastCrash)
                UpdateDialog()
              }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        progress.refresh()
        translator.refresh()
        speaker.refresh()
    }

    override fun onPause() {
        super.onPause()
        speaker.stop()
        listener.cancel()
        captions.stop()
        vosk.stop()
    }

    override fun onDestroy() {
        listener.cancel()
        captions.stop()
        vosk.release()
        speaker.shutdown()
        avatar.release()
        translator.close()
        reader.close()
        WhisperPack.release()
        super.onDestroy()
    }
}
