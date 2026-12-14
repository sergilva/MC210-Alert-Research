plugins { id("com.android.application") }

val releaseKeystorePath = System.getenv("MC210_KEYSTORE_PATH")
val releaseStorePassword = System.getenv("MC210_KEYSTORE_PASSWORD")
val releaseKeyAlias = System.getenv("MC210_KEY_ALIAS")
val releaseKeyPassword = System.getenv("MC210_KEY_PASSWORD")

android {
    namespace = "org.mc210alert.poc"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.mc210alert.poc"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.3.0"
    }

    signingConfigs {
        create("release") {
            if (!releaseKeystorePath.isNullOrBlank()) {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            if (!releaseKeystorePath.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}
