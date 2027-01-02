package com.ozdemir.konusbakalim.avatar

import ai.guiji.duix.sdk.client.Constant
import ai.guiji.duix.sdk.client.DUIX
import ai.guiji.duix.sdk.client.VirtualModelUtil
import ai.guiji.duix.sdk.client.render.RenderSink
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors

private const val TAG = "Arkadas"

/** Görüntü paketinin adresi (herkes için ortak, bir kez iner). */
private const val BASE_URL = "https://github.com/duixcom/Duix-Mobile/releases/download/v1.0.0/gj_dh_res.zip"

/**
 * Gerçek insan görüntüsü + sesi.
 * Verilen ses çalınırken yüzdeki ağız hareketleri telefonda hesaplanır.
 * Görüntü paketi yoksa aynı ses fotoğrafla birlikte çalınır.
 * Bütün işlevler ana iplikten çağrılır.
 */
class AvatarEngine(private val context: Context) {

    /** Canlı görüntü hazır */
    var ready by mutableStateOf(false)
        private set
    /** Şu anda konuşuyor */
    var talking by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)
        private set

    /** İndirme: 0..100, yoksa null */
    var progress by mutableStateOf<Int?>(null)
        private set
    var progressText by mutableStateOf("")
        private set
    var downloadError by mutableStateOf<String?>(null)
        private set
    /** Paketler değişince artar (ekran yeniden baksın) */
    var version by mutableIntStateOf(0)
        private set

    /** Konuşma bitince (ana iplikte) */
    var onDone: (() -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    /** Yerel motor aynı anda tek örnek çalışır: aç/kapat işleri sırayla */
    private val worker = Executors.newSingleThreadExecutor()
    private var duix: DUIX? = null
    private var openId = 0

    private var usingDuix = false
    private var playId = 0
    private var bytes = 0L
    private var startedAt = 0L
    private val player = PcmPlayer { main.post { finished(playId) } }

    // ---------------------------------------------------------------- paketler

    fun isInstalled(t: Teacher): Boolean = try {
        VirtualModelUtil.checkBaseConfig(context) && VirtualModelUtil.checkModel(context, t.id)
    } catch (_: Exception) {
        false
    }

    fun baseInstalled(): Boolean = try {
        VirtualModelUtil.checkBaseConfig(context)
    } catch (_: Exception) {
        false
    }

    fun download(t: Teacher) {
        if (progress != null) return
        downloadError = null
        progress = 0
        if (baseInstalled()) downloadModel(t)
        else fetch("Görüntü motoru iniyor (1/2)", { cb -> VirtualModelUtil.baseConfigDownload(context, BASE_URL, cb) }) { downloadModel(t) }
    }

    private fun downloadModel(t: Teacher) {
        if (VirtualModelUtil.checkModel(context, t.id)) {
            downloadFinished()
            return
        }
        fetch("${t.name} iniyor", { cb -> VirtualModelUtil.modelDownload(context, t.modelUrl, cb) }) { downloadFinished() }
    }

    private fun downloadFinished() {
        progress = null
        version++
    }

    private fun fetch(label: String, start: (VirtualModelUtil.ModelDownloadCallback) -> Unit, next: () -> Unit) {
        progressText = label
        progress = 0
        start(object : VirtualModelUtil.ModelDownloadCallback {
            private var last = -1
            private fun report(text: String, current: Long, total: Long) {
                val p = if (total > 0) (current * 100 / total).toInt().coerceIn(0, 100) else 0
                if (p == last) return
                last = p
                main.post {
                    progressText = text
                    progress = p
                }
            }

            override fun onDownloadProgress(url: String?, current: Long, total: Long) = report(label, current, total)
            override fun onUnzipProgress(url: String?, current: Long, total: Long) = report("Açılıyor", current, total)
            override fun onDownloadComplete(url: String?, dir: java.io.File?) {
                main.post { next() }
            }

            override fun onDownloadFail(url: String?, code: Int, msg: String?) {
                main.post {
                    progress = null
                    downloadError = "İndirilemedi. Wi-Fi'ye bağlanıp tekrar dene. ($code)"
                    version++
                }
            }
        })
    }

    // ---------------------------------------------------------------- görüntü

    fun open(t: Teacher, sink: RenderSink) {
        close()
        val id = ++openId
        problem = null
        worker.execute {
            try {
                // Kitaplık yüklenemezse uygulama kapanmasın: fotoğrafla devam
                System.loadLibrary("gjduix")
                if (id != openId) return@execute
                val d = DUIX(context, t.id, sink) { event, msg, _ ->
                    main.post { if (id == openId) onEvent(event, msg) }
                }
                duix = d
                var lips = 0; var all = 0; var ms = 0L
                d.setReporter { rc, lip, t -> all++; if (lip) { lips++; ms += t }; if (all % 50 == 0) Log.i(TAG, "kare=$all dudak=$lips rc=$rc ort=${if (lips > 0) ms / lips else 0}ms") }
                d.init()
            } catch (e: Throwable) {
                Log.e(TAG, "Görüntü açılamadı", e)
                main.post { if (id == openId) problem = "Canlı görüntü bu telefonda açılamadı, fotoğrafla devam ediyoruz." }
            }
        }
    }

    fun close() {
        openId++
        ready = false
        if (usingDuix) cancelPlay()
        worker.execute {
            val d = duix
            duix = null
            try {
                d?.releaseBlocking()
            } catch (e: Throwable) {
                Log.e(TAG, "Kapatılamadı", e)
            }
        }
    }

    private fun onEvent(event: String?, msg: String?) {
        Log.i(TAG, "olay $event $msg")
        when (event) {
            Constant.CALLBACK_EVENT_INIT_READY -> ready = true
            Constant.CALLBACK_EVENT_INIT_ERROR -> {
                Log.e(TAG, "Model açılamadı: $msg")
                problem = "Canlı görüntü açılamadı, fotoğrafla devam ediyoruz."
            }
            Constant.CALLBACK_EVENT_AUDIO_PLAY_END,
            Constant.CALLBACK_EVENT_AUDIO_PLAY_ERROR -> if (usingDuix) finished(playId)
        }
    }

    // ---------------------------------------------------------------- konuşma

    /** Yeni konuşma başlat; ses parçaları push ile gelir, end ile biter. */
    fun begin() {
        if (talking) cancelPlay()
        playId++
        bytes = 0
        startedAt = System.currentTimeMillis()
        talking = true
        usingDuix = ready && duix != null
        Log.i(TAG, "basla duix=$usingDuix")
        if (usingDuix) duix?.startPush() else player.begin()
    }

    fun push(pcm16k: ByteArray) {
        if (!talking || pcm16k.isEmpty()) return
        bytes += pcm16k.size
        if (usingDuix) {
            // Motor küçük parçaları sever
            var i = 0
            while (i < pcm16k.size) {
                val e = minOf(i + 6400, pcm16k.size)
                duix?.pushPcm(pcm16k.copyOfRange(i, e))
                i = e
            }
        } else {
            player.push(pcm16k)
        }
    }

    fun end() {
        if (!talking) return
        if (usingDuix) {
            // Motor en az 1 saniyelik ses ister; kısa ise sessizlik ekle
            val need = 40000 - bytes
            if (need > 0) push(ByteArray((need / 2 * 2).toInt()))
            duix?.stopPush()
        } else {
            player.end()
        }
        // Güvenlik: "bitti" haberi gelmezse mikrofon kapalı kalmasın
        val id = playId
        val left = bytes / 32 - (System.currentTimeMillis() - startedAt) + 5000
        main.postDelayed({ if (talking && id == playId) cancelPlay(notify = true) }, maxOf(5000, left))
    }

    fun stop() {
        if (talking) cancelPlay()
    }

    private fun cancelPlay(notify: Boolean = false) {
        if (usingDuix) {
            try {
                duix?.stopAudio()
            } catch (_: Throwable) {
            }
        } else {
            player.stop()
        }
        playId++
        talking = false
        if (notify) onDone?.invoke()
    }

    private fun finished(id: Int) {
        if (!talking || id != playId) return
        talking = false
        onDone?.invoke()
    }

    fun release() {
        stop()
        close()
        onDone = null
        worker.shutdown()
    }
}
