import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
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
            buildConfigField("String", "ADMIN_BACKEND_URL", "\"${restUrl("campus.adminBackendUrl", "campus.adminBackendUrl")}\"")
        }
        release {
            buildConfigField("String", "REST_BASE_URL", "\"${restUrl("campus.restBaseUrl", "campus.restBaseUrl")}\"")
            buildConfigField("String", "ADMIN_BACKEND_URL", "\"${restUrl("campus.adminBackendUrl", "campus.adminBackendUrl")}\"")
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
        viewBinding = true   // Lot 4 : écrans en Vues (XML)
        buildConfig = true
    }
}


// Le plugin Google Services exige google-services.json (étape 2).
// Il n'est appliqué que si le fichier est présent, pour que le projet compile avant l'étape 2.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

dependencies {

    // Artefacts AndroidX utilisés directement par le Java (EdgeToEdge, ActivityResult, OnBackPressedCallback, ContextCompat, ViewModel, LifecycleOwner…)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.runtime)
    // Lot 3 : ViewModels Java (LiveData) consommés par les Fragments
    implementation(libs.androidx.lifecycle.livedata)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.functions)

    // QR codes
    implementation(libs.zxing.embedded)

    // Lot 4 : interface en Vues (XML), Fragments, Navigation Component
    implementation(libs.google.material)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.navigation.fragment)
    implementation(libs.androidx.navigation.ui)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.swiperefreshlayout)

    // API REST
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)

    // App Check : Play Integrity en release, fournisseur debug en développement
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}
