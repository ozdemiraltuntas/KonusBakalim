package com.ozdemir.konusbakalim.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL

/**
 * Yapay zeka ses paketi (OpenAI Whisper "small", sherpa-onnx ile telefonda çalışır).
 * Bizim küçük paketimizin olmadığı dilleri (Yunanca, Arapça, Bulgarca, Korece…)
 * İNTERNETSİZ anlar. Bir kez Wi-Fi ile indirilir (~375 MB).
 */
object WhisperPack {

    private const val TAG = "KonusWhisper"
    private const val BASE = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/"
    private val FILES = listOf(
        "small-tokens.txt",
        "small-encoder.int8.onnx",
        "small-decoder.int8.onnx"
    )
    /** Yaklaşık toplam boyut (yüzde göstermek için) */
    private const val TOTAL_BYTES = 376_000_000L

    /** Whisper'ın bildiği diller (uygulamadaki dil kodlarıyla) */
    private val LANGS = setOf(
        "tr", "en", "de", "fr", "es", "it", "nl", "pt", "pl", "hr", "ro", "hu", "cs", "sv",
        "ru", "uk", "bg", "el", "ka", "ar", "fa", "ja", "zh", "ko", "he", "iw", "sr", "sk",
        "sl", "da", "no", "nb", "fi", "lt", "lv", "et", "sq", "mk", "az", "hi", "ur", "th", "vi", "id"
    )

    private lateinit var dir: File
    private val main = Handler(Looper.getMainLooper())

    var installed by mutableStateOf(false)
        private set
    /** İndirme yüzdesi; null = inmiyor */
    var progress by mutableStateOf<Int?>(null)
        private set
    var failure by mutableStateOf<String?>(null)
        private set

    fun init(context: Context) {
        dir = File(context.filesDir, "whisper-small").apply { mkdirs() }
        installed = File(dir, "DONE").exists()
    }

    fun supports(code: String): Boolean = LANGS.contains(code)
    val downloading: Boolean get() = progress != null

    private fun file(name: String) = File(dir, name)

    // ------------------------------------------------------------------ indirme

    fun download() {
        if (downloading || installed) return
        failure = null
        progress = 0
        Thread {
            try {
                val free = dir.usableSpace
                if (free < 450_000_000L) {
                    throw Exception("Telefonda yer yok (en az 450 MB boş yer gerekli)")
                }
                var doneBefore = 0L
                for (name in FILES) {
                    val target = file(name)
                    if (!target.exists()) fetch(name, target, doneBefore)
                    doneBefore += target.length()
                }
                File(dir, "DONE").writeText("ok")
                main.post {
                    progress = null
                    installed = true
                }
            } catch (e: Throwable) {
                Log.e(TAG, "İndirme hatası", e)
                main.post {
                    progress = null
                    failure = "İndirilemedi: ${e.message ?: "bağlantı hatası"}. Wi-Fi'ye bağlanıp tekrar bas, kaldığı yerden devam eder."
                }
            }
        }.start()
    }

    /** Dosyayı indir; yarım kaldıysa kaldığı yerden devam et. */
    private fun fetch(name: String, target: File, doneBefore: Long) {
        val part = File(dir, "$name.part")
        var tries = 0
        while (true) {
            try {
                fetchOnce(name, part, doneBefore)
                break
            } catch (e: Throwable) {
                tries++
                if (tries >= 4) throw e
                Thread.sleep(3000)
            }
        }
        if (!part.renameTo(target)) throw Exception("Dosya kaydedilemedi")
    }

    private fun fetchOnce(name: String, part: File, doneBefore: Long) {
        val have = if (part.exists()) part.length() else 0L
        var url = URL(BASE + name)
        var conn: HttpURLConnection
        var hops = 0
        while (true) {
            conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            conn.instanceFollowRedirects = false
            if (have > 0) conn.setRequestProperty("Range", "bytes=$have-")
            val rc = conn.responseCode
            if (rc in 301..308 && hops < 8) {
                val loc = conn.getHeaderField("Location") ?: throw Exception("Yönlendirme hatası")
                url = URL(url, loc)
                conn.disconnect()
                hops++
                continue
            }
            break
        }
        val rc = conn.responseCode
        val append = rc == 206
        if (rc != 200 && rc != 206) {
            conn.disconnect()
            if (rc == 416) return // zaten tamam
            throw Exception("Sunucu hatası ($rc)")
        }
        var written = if (append) have else 0L
        RandomAccessFile(part, "rw").use { out ->
            if (append) out.seek(have) else out.setLength(0)
            conn.inputStream.use { input ->
                val buf = ByteArray(64 * 1024)
                var last = -1
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    written += n
                    val p = (((doneBefore + written) * 100) / TOTAL_BYTES).toInt().coerceIn(0, 99)
                    if (p != last) {
                        last = p
                        main.post { if (progress != null) progress = p }
                    }
                }
            }
        }
        conn.disconnect()
    }

    fun delete() {
        release()
        dir.listFiles()?.forEach { it.delete() }
        installed = false
        failure = null
    }

    // ------------------------------------------------------------------ tanıma

    private var recognizer: OfflineRecognizer? = null
    private var recognizerLang: String? = null

    private fun whisperCode(code: String): String = when (code) {
        "iw" -> "he"
        "nb" -> "no"
        else -> code
    }

    /** Yapay zekayı hafızaya yükle (ARKA PLANDA çağır; ilk sefer birkaç saniye sürer). */
    @Synchronized
    fun load(code: String): OfflineRecognizer {
        val lang = whisperCode(code)
        val r = recognizer
        if (r != null && recognizerLang == lang) return r
        if (!installed) throw IllegalStateException("Yapay zeka ses paketi indirilmedi")
        r?.release()
        recognizer = null
        val whisper = OfflineWhisperModelConfig(
            encoder = file("small-encoder.int8.onnx").absolutePath,
            decoder = file("small-decoder.int8.onnx").absolutePath,
            language = lang,
            task = "transcribe"
        )
        val model = OfflineModelConfig(
            whisper = whisper,
            tokens = file("small-tokens.txt").absolutePath,
            numThreads = 4,
            modelType = "whisper"
        )
        val config = OfflineRecognizerConfig(modelConfig = model)
        val created = OfflineRecognizer(config = config)
        recognizer = created
        recognizerLang = lang
        return created
    }

    /** Ses kaydını yazıya çevir (ARKA PLANDA çağır). */
    fun transcribe(samples: FloatArray, code: String): String {
        val r = load(code)
        val stream = r.createStream()
        try {
            stream.acceptWaveform(samples, 16000)
            r.decode(stream)
            return clean(r.getResult(stream).text)
        } finally {
            stream.release()
        }
    }

    /** "[Müzik]", "(alkış)" gibi ekleri at. */
    private fun clean(text: String): String =
        text.replace(Regex("\\[[^\\]]*\\]"), " ")
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    @Synchronized
    fun release() {
        try {
            recognizer?.release()
        } catch (_: Throwable) {
        }
        recognizer = null
        recognizerLang = null
    }
}
