package com.ozdemir.konusbakalim.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Kesintisiz dinleme (Vosk) dil paketleri.
 * Her paket bir kez internetle indirilir (~30-50 MB), sonra internetsiz çalışır.
 */
class VoskModels(context: Context) {

    companion object {
        /** Dil kodu -> küçük (telefon için) model adı */
        val NAMES = mapOf(
            "en" to "vosk-model-small-en-us-0.15",
            "tr" to "vosk-model-small-tr-0.3",
            "de" to "vosk-model-small-de-0.15",
            "fr" to "vosk-model-small-fr-0.22",
            "es" to "vosk-model-small-es-0.42",
            "it" to "vosk-model-small-it-0.22",
            "ru" to "vosk-model-small-ru-0.22",
            "pt" to "vosk-model-small-pt-0.3",
            "nl" to "vosk-model-small-nl-0.22",
            "pl" to "vosk-model-small-pl-0.22",
            "uk" to "vosk-model-small-uk-v3-small",
            "fa" to "vosk-model-small-fa-0.5",
            "zh" to "vosk-model-small-cn-0.22",
            "ja" to "vosk-model-small-ja-0.22"
        )
        private const val BASE = "https://alphacephei.com/vosk/models/"
    }

    private val root = File(context.filesDir, "vosk").apply { mkdirs() }
    private val main = Handler(Looper.getMainLooper())

    var installed by mutableStateOf(scan())
        private set
    /** İndirme yüzdesi (dil kodu -> 0..100). */
    var progress by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var failures by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun supports(code: String): Boolean = NAMES.containsKey(code)
    fun isInstalled(code: String): Boolean = installed.contains(code)
    fun isDownloading(code: String): Boolean = progress.containsKey(code)

    private fun scan(): Set<String> =
        NAMES.keys.filter { code ->
            val dir = File(root, code)
            File(dir, "DONE").exists() && findModelRoot(dir, 0) != null
        }.toSet()

    /**
     * Modelin asıl klasörü.
     * Yeni paketlerde içinde "am" / "conf" klasörleri olur; eski paketlerde (Türkçe gibi)
     * "final.mdl" ve "mfcc.conf" dosyaları doğrudan klasörün içindedir. İkisini de tanı.
     */
    fun modelDir(code: String): File? {
        val dir = File(root, code)
        if (!File(dir, "DONE").exists()) return null
        return findModelRoot(dir, 0)
    }

    private fun findModelRoot(d: File, depth: Int): File? {
        if (looksLikeModel(d)) return d
        if (depth >= 3) return null
        val subs = d.listFiles()?.filter { it.isDirectory } ?: return null
        for (s in subs) {
            val found = findModelRoot(s, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun looksLikeModel(d: File) =
        File(d, "am").isDirectory ||
            File(d, "conf").isDirectory ||
            File(d, "final.mdl").exists() ||
            (File(d, "mfcc.conf").exists() && File(d, "HCLr.fst").exists())

    fun download(code: String) {
        val name = NAMES[code] ?: return
        if (isDownloading(code)) return
        failures = failures - code
        progress = progress + (code to 0)
        Thread {
            val tmp = File(root, "$code.tmp")
            try {
                tmp.deleteRecursively()
                tmp.mkdirs()
                var url = URL("$BASE$name.zip")
                var conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 20000
                conn.readTimeout = 30000
                conn.instanceFollowRedirects = true
                // http -> https yönlendirmesini elle izle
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
                var readBytes = 0L
                var lastPercent = -1
                val counting = object : FilterInputStream(conn.inputStream) {
                    override fun read(): Int {
                        val r = super.read()
                        if (r >= 0) count(1)
                        return r
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        val r = super.read(b, off, len)
                        if (r > 0) count(r.toLong())
                        return r
                    }

                    private fun count(n: Long) {
                        readBytes += n
                        val p = ((readBytes * 100) / total).toInt().coerceIn(0, 99)
                        if (p != lastPercent) {
                            lastPercent = p
                            main.post { progress = progress + (code to p) }
                        }
                    }
                }
                unzip(counting, tmp)
                conn.disconnect()

                val target = File(root, code)
                target.deleteRecursively()
                if (!tmp.renameTo(target)) throw Exception("Dosya taşınamadı")
                File(target, "DONE").writeText("ok")
                main.post {
                    progress = progress - code
                    installed = scan()
                }
            } catch (e: Throwable) {
                tmp.deleteRecursively()
                main.post {
                    progress = progress - code
                    failures = failures + (code to "İndirilemedi: ${e.message ?: "bağlantı hatası"}. Wi-Fi'ye bağlanıp tekrar dene.")
                }
            }
        }.start()
    }

    private fun unzip(input: InputStream, dest: File) {
        val destPath = dest.canonicalPath + File.separator
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val out = File(dest, entry.name)
                // Güvenlik: klasör dışına yazma
                if (!out.canonicalPath.startsWith(destPath)) {
                    zip.closeEntry()
                    continue
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zip.copyTo(it) }
                }
                zip.closeEntry()
            }
        }
    }

    // Tek bir model hafızada tutulur (yüklemek birkaç saniye sürer)
    private var cachedCode: String? = null
    private var cachedModel: org.vosk.Model? = null

    /** Modeli yükle (ARKA PLANDA çağır). Aynı dil ise hafızadakini verir. */
    @Synchronized
    fun model(code: String): org.vosk.Model {
        val c = cachedModel
        if (c != null && cachedCode == code) return c
        val dir = modelDir(code) ?: throw IllegalStateException("Paket yok")
        c?.close()
        val m = org.vosk.Model(dir.absolutePath)
        cachedModel = m
        cachedCode = code
        return m
    }

    @Synchronized
    fun releaseModel() {
        cachedModel?.close()
        cachedModel = null
        cachedCode = null
    }

    fun delete(code: String) {
        if (cachedCode == code) releaseModel()
        File(root, code).deleteRecursively()
        installed = scan()
    }
}
