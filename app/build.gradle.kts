plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// [GB Flash Player] Signature de publication SUR LE PC (13/12) : si le dossier %USERPROFILE%\GBFP_cles existe
// (clé gbfp-release.jks + lignée + fichier « MOTS DE PASSE »), Android Studio signe tout seul :
//  - la version Google Play (.aab, variante playRelease) avec la clé de publication ;
//  - l'APK Discord (discordRelease) avec la rotation debug → publication (mise à jour sans désinstaller).
// Sans ce dossier (tout autre PC) : signature avec la clé de debug de ce PC. Aucune clé ni mot de passe dans le dépôt.
val clesDir = File(System.getProperty("user.home"), "GBFP_cles")
val releaseKs = File(clesDir, "gbfp-release.jks")
val lineageFile = File(clesDir, "gbfp-lineage.bin")
val releasePass: String? = File(clesDir, "MOTS DE PASSE - A GARDER PRECIEUSEMENT.txt").takeIf { it.isFile }
    ?.readLines()?.firstOrNull { it.startsWith("Mot de passe") }?.substringAfter(" : ")?.trimEnd()
    ?: System.getenv("RELEASE_KEYSTORE_PASSWORD")
val clePublication = releaseKs.isFile && !releasePass.isNullOrEmpty()

android {
    namespace = "fr.alanpradet.gbflashplayer"
    compileSdk = 36

    defaultConfig {
        applicationId = "fr.alanpradet.gbflashplayer"
        minSdk = 26
        // Google Play : nouvelles applis et mises à jour en Android 16 (API 36) depuis le 31/08/2026
        targetSdk = 36
        versionCode = 100
        versionName = "1.0.2"
        // arm64 (téléphones, Retroid…) + armeabi-v7a (Android TV 32 bits, ex. TCL). Les cœurs libretro doivent exister
        // dans jniLibs/<abi>/ pour CHAQUE architecture listée (voir CORES_32BITS.md).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        // Nom affiché sous l'icône (la variante « beta » a le sien, voir plus bas)
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    signingConfigs {
        if (clePublication) create("publication") {
            storeFile = releaseKs
            storePassword = releasePass
            keyAlias = "gbfp"
            keyPassword = releasePass
        }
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
        // (fr.alanpradet.gbflashplayer.beta), autre nom sous l'icône. Ses données (bibliothèque, saves, réglages)
        // sont séparées de celles de la version officielle. Tâche : :app:assembleDiscordBeta.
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

// Version Google Play signée avec la clé de publication (si elle est sur ce PC)
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        if (clePublication && variant.flavorName == "play")
            variant.signingConfig.setConfig(android.signingConfigs.getByName("publication"))
    }
}

// APK Discord : re-signé avec la rotation (v1/v2 clé debug pour Android 8, v3 lignée à partir d'Android 9)
val signerAvecRotation = tasks.register<Exec>("signerAvecRotation") {
    val apk = layout.buildDirectory.file("outputs/apk/discord/release/app-discord-release.apk")
    val sdk = androidComponents.sdkComponents.sdkDirectory
    onlyIf { clePublication && lineageFile.isFile && apk.get().asFile.isFile }
    doFirst {
        val bt = sdk.get().asFile.resolve("build-tools").listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.name }
            ?: error("build-tools introuvable")
        val tool = bt.resolve(if (System.getProperty("os.name").startsWith("Windows")) "apksigner.bat" else "apksigner")
        val debugKs = File(System.getProperty("user.home"), ".android/debug.keystore")
        environment("RELEASE_PASS", releasePass ?: "")
        commandLine(tool.absolutePath, "sign",
            "--ks", debugKs.absolutePath, "--ks-key-alias", "androiddebugkey", "--ks-pass", "pass:android", "--key-pass", "pass:android",
            "--next-signer", "--ks", releaseKs.absolutePath, "--ks-key-alias", "gbfp", "--ks-pass", "env:RELEASE_PASS", "--key-pass", "env:RELEASE_PASS",
            "--lineage", lineageFile.absolutePath, "--rotation-min-sdk-version", "28",
            "--v1-signing-enabled", "true", "--v2-signing-enabled", "true", "--v3-signing-enabled", "true",
            apk.get().asFile.absolutePath)
    }
}
tasks.matching { it.name == "assembleDiscordRelease" }.configureEach { finalizedBy(signerAvecRotation) }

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
