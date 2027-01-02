pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Tesseract (Yunanca vb. kamera okuma) JitPack'ten gelir
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "CepCevirmeni"
include(":app")
include(":duix")
