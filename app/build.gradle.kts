plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "fr.alanpradet.fgbxplayer"
    compileSdk = 36

    defaultConfig {
        applicationId = "fr.alanpradet.fgbxplayer"
        minSdk = 26
        // Google Play : nouvelles applis et mises à jour en Android 16 (API 36) depuis le 31/08/2026
        targetSdk = 36
        versionCode = 96
        versionName = "0.9.6 Beta"
        // arm64 (téléphones, Retroid…) + armeabi-v7a (Android TV 32 bits, ex. TCL). Les cœurs libretro doivent exister
        // dans jniLibs/<abi>/ pour CHAQUE architecture listée (voir CORES_32BITS.md).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        // Nom affiché sous l'icône (la variante « beta » a le sien, voir plus bas)
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // [GB Flash Player] APK release SIGNÉ avec la même clé que les versions debug d'avant :
            // installable directement, et les testeurs peuvent mettre à jour sans désinstaller.
            // (Pour la version publique, on passera à une vraie clé de publication.)
            signingConfig = signingConfigs.getByName("debug")
        }
        // [GB Flash Player] Version de test installable À CÔTÉ de la version officielle : autre identifiant
        // (fr.alanpradet.fgbxplayer.beta), autre nom sous l'icône. Ses données (bibliothèque, saves, réglages)
        // sont séparées de celles de la version officielle. Compilée par la CI : :app:assembleBeta.
        create("beta") {
            initWith(getByName("release"))
            applicationIdSuffix = ".beta"
            versionNameSuffix = " (test)"
            manifestPlaceholders["appLabel"] = "GB Flash Player (test)"
            matchingFallbacks += listOf("release")   // modules :music et :libretrodroid : variante release
        }
    }
    // [GB Flash Player] Deux canaux de diffusion (13/12) :
    //  - « discord » : APK diffusé hors Play (Discord, Releases GitHub), avec « Accès à tous les fichiers »
    //    pour lire les dossiers de ROM choisis (RetroArch…) sur Android 11 et plus ;
    //  - « play » : version Google Play (fichier .aab), SANS cette permission (refusée par Google pour ce type
    //    d'appli) : les dossiers de ROM choisis n'y sont proposés que jusqu'à Android 10.
    flavorDimensions += "canal"
    productFlavors {
        create("discord") {
            dimension = "canal"
            isDefault = true
            buildConfigField("boolean", "PLAY", "false")
        }
        create("play") {
            dimension = "canal"
            buildConfigField("boolean", "PLAY", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    // [GB Flash Player] L'analyse « lint » de la compilation release plante sur MusicLibrary.kt (bogue de lint
    // lui-même : « Unexpected owner function: null », pas une erreur du code) : elle ne bloque plus la compilation.
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    // [GB Flash Player] Moteur de musique des jeux (gbsplay modifié + recherche automatique), en C (onglet Musique)
    externalNativeBuild {
        cmake {
            version = "3.22.1"
            path = file("src/main/cpp/musique/CMakeLists.txt")
        }
    }
    packaging {
        jniLibs { useLegacyPackaging = true }       // LibretroDroid charge les cœurs depuis nativeLibraryDir
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.13.1")

    // USB série (CH340 du GBxCart RW) — MIT
    implementation("com.github.mik3y:usb-serial-for-android:3.8.1")
    // Moteur libretro pour Android (GPL v3) — cœurs Gambatte (GB/GBC) et mGBA (GBA)
    // LibretroDroid 0.13.0 + correctifs audio [GB Flash Player], compilé depuis ../libretrodroid (NE PAS remettre JitPack)
    implementation(project(":libretrodroid"))
    // Moteurs de musique spécialisés de Smalink (GBMusicTest) : LADX, Oracles, Tetris, GB Studio (hUGE), Maxmod…
    implementation(project(":music"))

    // Chargement asynchrone des jaquettes Libretro
    implementation("io.coil-kt:coil-compose:2.7.0")
}
