package com.ozdemir.konusbakalim

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Uygulama kapanırsa hatayı bir dosyaya yazar.
 * Bir sonraki açılışta ekranda gösterilir (ekran görüntüsü alıp geliştiriciye gönderilir).
 */
object CrashReporter {

    private fun file(context: Context) = File(context.filesDir, "son_hata.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Vosk'un kendi mikrofon iş parçacığındaki hata: o iş parçacığı biter,
            // uygulama kapanmasın (dinleme durur, kullanıcı tekrar basabilir).
            if (thread != android.os.Looper.getMainLooper().thread &&
                error.stackTrace.any { it.className.startsWith("org.vosk") }
            ) {
                android.util.Log.e("KonusCrash", "Vosk iş parçacığı hatası (yutuldu)", error)
                return@setDefaultUncaughtExceptionHandler
            }
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val version = try {
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName
                } catch (_: Exception) {
                    "?"
                }
                val time = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US).format(Date())
                file(app).writeText(
                    "Sürüm: $version\nZaman: $time\nİş parçacığı: ${thread.name}\n\n" +
                        sw.toString().take(6000)
                )
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Kaydedilmiş hata varsa metnini verir ve dosyayı siler. */
    fun takeLast(context: Context): String? {
        val f = file(context)
        if (!f.exists()) return null
        val text = try {
            f.readText()
        } catch (_: Exception) {
            null
        }
        f.delete()
        return text
    }
}
