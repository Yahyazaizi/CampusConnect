import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Signature de publication : lue dans keystore.properties (fichier absent = build release non signé)
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// Lit une propriété Gradle d'URL ; les guillemets et antislashs sont retirés pour ne jamais casser le code généré.
fun restUrl(primary: String, fallback: String): String =
    (providers.gradleProperty(primary).orElse(providers.gradleProperty(fallback)).orElse("").get())
        .trim().replace("\"", "").replace("\\", "")

android {
    namespace = "com.campusconnect.app"
    compileSdk = 36

    lint {
        disable += "PropertyEscape"
    }

    defaultConfig {
        applicationId = "com.campusconnect.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (!keystoreProps.isEmpty) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // URL de base de l'API REST : propriétés Gradle (gradle.properties ou ~/.gradle/gradle.properties), vides par défaut.
        // Ce n'est pas un secret ; aucune clé d'API n'est embarquée dans l'application.
        debug {
            buildConfigField("String", "REST_BASE_URL", "\"${restUrl("campus.restBaseUrl.debug", "campus.restBaseUrl")}\"")
        }
        release {
            buildConfigField("String", "REST_BASE_URL", "\"${restUrl("campus.restBaseUrl", "campus.restBaseUrl")}\"")
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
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

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Le plugin Google Services exige google-services.json (étape 2).
// Il n'est appliqué que si le fichier est présent, pour que le projet compile avant l'étape 2.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.functions)
    implementation(libs.kotlinx.coroutines.play.services)

    // QR codes
    implementation(libs.zxing.embedded)

    // API REST
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)

    // App Check : Play Integrity en release, fournisseur debug en développement
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}
