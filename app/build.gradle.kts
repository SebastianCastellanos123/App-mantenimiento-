import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun local(key: String) = localProps.getProperty(key, "").trim()

// Llave de firma propia (carpeta firma/, fuera del repositorio). Con ella las versiones nuevas
// se instalan encima de las viejas desde cualquier PC que tenga una copia de esa carpeta.
val firmaProps = Properties().apply {
    val f = rootProject.file("firma/firma.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.jcmantenimiento.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.jcmantenimiento.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "1.1.0"
        // Datos del servidor: salen de local.properties, nunca del código.
        buildConfigField("String", "SUPABASE_URL", "\"${local("supabase.url")}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${local("supabase.publishableKey")}\"")
    }

    signingConfigs {
        if (firmaProps.getProperty("storeFile") != null) {
            create("propia") {
                storeFile = rootProject.file(firmaProps.getProperty("storeFile"))
                storePassword = firmaProps.getProperty("storePassword")
                keyAlias = firmaProps.getProperty("keyAlias")
                keyPassword = firmaProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // La versión de prueba se instala aparte ("J.C. Prueba") y no pisa la de tu papá.
        debug {
            applicationIdSuffix = ".prueba"
            resValue("string", "app_name", "J.C. Prueba")
        }
        release {
            resValue("string", "app_name", "J.C. Mantenimiento")
            signingConfig = signingConfigs.findByName("propia")
            optimization {
                enable = true
            }
            proguardFiles("proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.okhttp)
    implementation(libs.androidx.work)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
