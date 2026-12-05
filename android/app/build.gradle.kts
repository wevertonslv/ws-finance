plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// endereço do app web (GitHub Pages) e versão, vindos do workflow; padrão para builds locais
val appUrl: String = (project.findProperty("appUrl") as String?) ?: "https://wevertonslv.github.io/ws-finance/"
val vCode: Int = ((project.findProperty("versionCode") as String?) ?: "1").toInt()
val vName: String = (project.findProperty("versionName") as String?) ?: "1.0"

android {
    namespace = "br.wsfinance.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.wsfinance.app"
        minSdk = 26
        targetSdk = 35
        versionCode = vCode
        versionName = vName
        buildConfigField("String", "APP_URL", "\"$appUrl\"")
    }

    val ksPath: String? = System.getenv("WSF_KEYSTORE_PATH")
    val hasKs = ksPath != null && file(ksPath).exists()
    signingConfigs {
        if (hasKs) create("release") {
            storeFile = file(ksPath!!)
            storePassword = System.getenv("WSF_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("WSF_KEY_ALIAS") ?: "wsf"
            keyPassword = System.getenv("WSF_KEY_PASSWORD") ?: System.getenv("WSF_KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // sem a chave própria, assina com a de depuração (instala, mas cada build pode ter outra chave)
            signingConfig = signingConfigs.getByName(if (hasKs) "release" else "debug")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.webkit:webkit:1.13.0")
}
