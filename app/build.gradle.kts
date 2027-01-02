plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ozdemir.konusbakalim"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ozdemir.konusbakalim"
        minSdk = 26
        targetSdk = 35
        versionCode = 29
        versionName = "2.0.0"

        // Sadece günümüz telefonlarının işlemcisi (64 bit ARM): APK çok küçülür
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    // İmza: GitHub'da APK yapılırken anahtar app/konus.jks olarak konur (gizli, depoda yok)
    val konusKey = file("konus.jks")
    signingConfigs {
        if (konusKey.exists()) {
            create("konus") {
                storeFile = konusKey
                storePassword = "konusbakalim"
                keyAlias = "konus"
                keyPassword = "konusbakalim"
            }
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    buildTypes {
        release {
            if (konusKey.exists()) signingConfig = signingConfigs.getByName("konus")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }

    // Birden fazla kütüphanede aynı yardımcı dosya olabilir: birini seç
    packaging {
        jniLibs {
            // Kitaplıklar APK içinde sıkıştırılsın: indirme küçük kalsın
            useLegacyPackaging = true
            pickFirsts += "**/libc++_shared.so"
            pickFirsts += "**/libonnxruntime.so"
        }
    }

    // APK adı: KonusBakalim-v1.0.0.apk (app-debug.apk yerine)
    applicationVariants.all {
        val variant = this
        outputs.all {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            output.outputFileName = "KonusBakalim-v${variant.versionName}.apk"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // İnternetsiz çeviri ve kameradan yazı okuma (Google ML Kit)
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Otomatik dil algılama (internetsiz)
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // Canlı kamera çevirisi (CameraX)
    val cameraX = "1.3.4"
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")

    // Kesintisiz, internetsiz ses tanıma (altyazı / sesli tercüman)
    implementation("com.alphacephei:vosk-android:0.3.47@aar")
    implementation("net.java.dev.jna:jna:5.13.0@aar")

    // Latin dışı alfabeler için kamera okuma (Yunanca, Rusça, Arapça…) - internetsiz
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.7.0")

    // Yapay zeka ses tanıma (Whisper) - Yunanca vb. dilleri internetsiz anlar
    implementation("com.github.k2-fsa:sherpa-onnx:v1.12.29")

    // Gerçek insan görüntülü öğretmen (telefonda çalışır)
    implementation(project(":duix"))
    // Canlı sesli sohbet bağlantısı
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
