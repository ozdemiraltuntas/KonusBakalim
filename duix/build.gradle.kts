// Gerçek insan görüntüsü: Duix Mobile (duix.com), telefonda çalışır.
// Lisans: LICENSE-DUIX.md  ·  Yerel kitaplıklar Duix-Mobile kaynağından derlendi.
plugins {
    id("com.android.library")
}

android {
    namespace = "ai.guiji.duix.sdk.client"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        buildConfigField("String", "VERSION_NAME", "\"4.1.1\"")
        buildConfigField("int", "VERSION_CODE", "13")
        consumerProguardFiles("consumer-rules.pro")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = false }
}

dependencies {
    api(files("libs/resource_loader.jar"))
}
