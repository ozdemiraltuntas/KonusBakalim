package com.ozdemir.konusbakalim.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Uygulama içi güncelleme: GitHub'daki son sürümü (Releases) kontrol eder,
 * yenisi varsa indirip kurar. Android Studio gerekmez.
 */
object Updater {

    private const val REPO = "ozdemiraltuntas/KonusBakalim"
    private const val PREFS = "konus_guncelleme"

    data class Release(val version: String, val url: String, val notes: String)

    var available by mutableStateOf<Release?>(null)
        private set
    /** İndirme yüzdesi; null = inmiyor */
    var progress by mutableStateOf<Int?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private val main = Handler(Looper.getMainLooper())

    fun currentVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    } catch (_: Exception) {
        "0"
    }

    private fun newer(a: String, b: String): Boolean {
        val x = a.trimStart('v', 'V').split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val y = b.trimStart('v', 'V').split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val p = x.getOrElse(i) { 0 }
            val q = y.getOrElse(i) { 0 }
            if (p != q) return p > q
        }
        return false
    }

    /** Açılışta: günde en fazla bir kez kontrol et. */
    fun checkDaily(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getLong("son", 0L)
        if (System.currentTimeMillis() - last < 6 * 3600_000L) return
        prefs.edit().putLong("son", System.currentTimeMillis()).apply()
        check(context, manual = false)
    }

    /** manual = kullanıcı bastı: "güncel" / hata mesajı da göster. */
    fun check(context: Context, manual: Boolean) {
        val current = currentVersion(context)
        if (manual) message = "Kontrol ediliyor…"
        Thread {
            try {
                val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "KonusBakalim")
                val code = conn.responseCode
                if (code != 200) throw Exception("Sunucu cevabı $code")
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                conn.disconnect()
                val tag = json.optString("tag_name").trimStart('v', 'V')
                val assets = json.optJSONArray("assets")
                var url = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk")) {
                            url = a.optString("browser_download_url")
                            break
                        }
                    }
                }
                val notes = json.optString("body").trim()
                main.post {
                    if (url.isNotBlank() && newer(tag, current)) {
                        available = Release(tag, url, notes)
                        message = null
                    } else if (manual) {
                        message = "Uygulama güncel (Sürüm $current)."
                    }
                }
            } catch (e: Throwable) {
                main.post {
                    if (manual) message = "Kontrol edilemedi: ${e.message ?: "internet yok"}"
                }
            }
        }.start()
    }

    fun dismiss() {
        available = null
        message = null
    }

    fun clearMessage() {
        message = null
    }

    /** İndir ve kur. */
    fun install(context: Context) {
        val rel = available ?: return
        if (progress != null) return
        // Android 8+: "bilinmeyen uygulamaları yükle" izni gerekli
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            message = "Bir kerelik izin: açılan ekranda \"Bu kaynaktan izin ver\"i aç, geri gel ve tekrar \"Güncelle\"ye bas."
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
            return
        }
        progress = 0
        message = null
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "KonusBakalim-v${rel.version}.apk")
        Thread {
            try {
                var url = URL(rel.url)
                var conn: HttpURLConnection
                var hops = 0
                while (true) {
                    conn = url.openConnection() as HttpURLConnection
                    conn.connectTimeout = 20000
                    conn.readTimeout = 60000
                    conn.instanceFollowRedirects = false
                    conn.setRequestProperty("User-Agent", "KonusBakalim")
                    val rc = conn.responseCode
                    if (rc in 301..308 && hops < 8) {
                        url = URL(url, conn.getHeaderField("Location"))
                        conn.disconnect()
                        hops++
                        continue
                    }
                    if (rc != 200) throw Exception("İndirme hatası ($rc)")
                    break
                }
                val total = conn.contentLengthLong
                var done = 0L
                file.outputStream().use { out ->
                    conn.inputStream.use { input ->
                        val buf = ByteArray(64 * 1024)
                        var last = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) {
                                val p = ((done * 100) / total).toInt()
                                if (p != last) {
                                    last = p
                                    main.post { progress = p }
                                }
                            }
                        }
                    }
                }
                conn.disconnect()
                main.post {
                    progress = null
                    openInstaller(context, file)
                }
            } catch (e: Throwable) {
                main.post {
                    progress = null
                    message = "İndirilemedi: ${e.message ?: "bağlantı hatası"}. Tekrar dene."
                }
            }
        }.start()
    }

    private fun openInstaller(context: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            message = "Kurulum açılamadı: ${e.message}"
        }
    }
}

/** Yeni sürüm penceresi (her ekranın üstünde). */
@Composable
fun UpdateDialog() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Updater.checkDaily(context) }

    val rel = Updater.available
    val msg = Updater.message
    val p = Updater.progress
    if (rel != null) {
        AlertDialog(
            onDismissRequest = { if (p == null) Updater.dismiss() },
            title = { Text("Yeni sürüm: ${rel.version}") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when {
                        p != null -> {
                            Text("İniyor… %$p")
                            LinearProgressIndicator(
                                progress = { p / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            )
                        }
                        msg != null -> Text(msg)
                        else -> Text(
                            (if (rel.notes.isNotBlank()) rel.notes + "\n\n" else "") +
                                "Güncelle'ye bas: indirir ve kurar. Dil paketlerin silinmez."
                        )
                    }
                }
            },
            confirmButton = {
                if (p == null) TextButton(onClick = { Updater.install(context) }) { Text("Güncelle") }
            },
            dismissButton = {
                if (p == null) TextButton(onClick = { Updater.dismiss() }) { Text("Sonra") }
            }
        )
    } else if (msg != null) {
        AlertDialog(
            onDismissRequest = { Updater.clearMessage() },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { Updater.clearMessage() }) { Text("Tamam") } }
        )
    }
}

