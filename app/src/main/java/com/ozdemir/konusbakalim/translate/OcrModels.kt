package com.ozdemir.konusbakalim.translate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Kamerada bir dilin yazısı nasıl okunur? */
enum class CameraMode { LATIN, TESSERACT, NONE }

/**
 * Latin dışı alfabeler için internetsiz kamera okuma (Tesseract).
 * Her dilin paketi (~1-5 MB) bir kez indirilir.
 */
class OcrModels(context: Context) {

    companion object {
        /** Uygulama dil kodu -> Tesseract dil kodu */
        val TESS = mapOf(
            "el" to "ell", // Yunanca
            "ru" to "rus", // Rusça
            "uk" to "ukr", // Ukraynaca
            "bg" to "bul", // Bulgarca
            "ka" to "kat", // Gürcüce
            "ar" to "ara", // Arapça
            "fa" to "fas"  // Farsça
        )
        private const val BASE = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/"
        private val LATIN = setOf(
            "tr", "en", "de", "fr", "es", "it", "nl", "pt", "pl", "hr", "ro", "hu", "cs", "sv"
        )

        fun modeOf(code: String): CameraMode = when {
            LATIN.contains(code) -> CameraMode.LATIN
            TESS.containsKey(code) -> CameraMode.TESSERACT
            else -> CameraMode.NONE
        }
    }

    private val root = File(context.filesDir, "tess")
    private val dataDir = File(root, "tessdata").apply { mkdirs() }
    private val main = Handler(Looper.getMainLooper())

    var installed by mutableStateOf(scan())
        private set
    var progress by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var failures by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    private fun scan(): Set<String> =
        TESS.filter { File(dataDir, "${it.value}.traineddata").let { f -> f.exists() && f.length() > 100_000 } }
            .keys

    fun isInstalled(code: String) = installed.contains(code)
    fun isDownloading(code: String) = progress.containsKey(code)

    /** Bu dilin kamerası kullanıma hazır mı? */
    fun cameraReady(code: String): Boolean = when (modeOf(code)) {
        CameraMode.LATIN -> true
        CameraMode.TESSERACT -> isInstalled(code)
        CameraMode.NONE -> false
    }

    fun download(code: String) {
        val t = TESS[code] ?: return
        if (isDownloading(code)) return
        failures = failures - code
        progress = progress + (code to 0)
        Thread {
            val tmp = File(dataDir, "$t.part")
            try {
                var url = URL("$BASE$t.traineddata")
                var conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 20000
                conn.readTimeout = 30000
                var hops = 0
                while (conn.responseCode in 301..308 && hops < 5) {
                    val loc = conn.getHeaderField("Location") ?: break
                    url = URL(url, loc)
                    conn.disconnect()
                    conn = url.openConnection() as HttpURLConnection
                    conn.connectTimeout = 20000
                    conn.readTimeout = 30000
                    hops++
                }
                if (conn.responseCode != 200) throw Exception("Sunucu hatası (${conn.responseCode})")
                val total = conn.contentLengthLong.coerceAtLeast(1L)
                var done = 0L
                var last = -1
                conn.inputStream.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val p = ((done * 100) / total).toInt().coerceIn(0, 99)
                            if (p != last) {
                                last = p
                                main.post { progress = progress + (code to p) }
                            }
                        }
                    }
                }
                conn.disconnect()
                val target = File(dataDir, "$t.traineddata")
                target.delete()
                if (!tmp.renameTo(target)) throw Exception("Dosya taşınamadı")
                main.post {
                    progress = progress - code
                    installed = scan()
                }
            } catch (e: Throwable) {
                tmp.delete()
                main.post {
                    progress = progress - code
                    failures = failures + (code to "İndirilemedi: ${e.message ?: "bağlantı hatası"}")
                }
            }
        }.start()
    }

    fun delete(code: String) {
        val t = TESS[code] ?: return
        File(dataDir, "$t.traineddata").delete()
        installed = scan()
    }

    /**
     * Fotoğraftaki yazıları satır satır oku. ARKA PLANDA çağır (1-3 saniye sürer).
     * Dönen kutular bitmap koordinatlarındadır.
     */
    fun read(bitmap: Bitmap, code: String): List<Pair<String, Rect>> {
        val t = TESS[code] ?: return emptyList()
        val api = TessBaseAPI()
        try {
            if (!api.init(root.absolutePath, t)) throw IllegalStateException("Kamera paketi açılamadı")
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
            val bmp = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap
            else bitmap.copy(Bitmap.Config.ARGB_8888, false)
            api.setImage(bmp)
            api.getUTF8Text() // okumayı başlatır
            val out = ArrayList<Pair<String, Rect>>()
            val level = TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE
            val it = api.getResultIterator()
            if (it != null) {
                it.begin()
                do {
                    val text = it.getUTF8Text(level)?.trim().orEmpty()
                    val conf = it.confidence(level)
                    val rect = it.getBoundingRect(level)
                    if (text.length >= 2 && conf >= 45f && text.count { c -> c.isLetter() } >= 2) {
                        out.add(text to rect)
                    }
                } while (it.next(level))
                it.delete()
            }
            return out
        } finally {
            api.recycle()
        }
    }
}
