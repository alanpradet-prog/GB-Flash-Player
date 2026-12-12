// LibretroDroid 0.13.0 intégré en module local, avec les correctifs audio [GB Flash Player] :
//  - src/main/cpp/fpssync.cpp : facteur d'étirement audio inversé (craquements en Super Game Boy)
//  - src/main/cpp/audio.cpp / audio.h : débordement de tampon en turbo (plantage mGBA SGB)
// Licence GPL v3 (comme l'original : https://github.com/Swordfish90/LibretroDroid).
plugins {
    id("com.android.library")
}

android {
    namespace = "com.swordfish.libretrodroid"
    compileSdk = 36

    defaultConfig {
        minSdk = 21
        consumerProguardFiles("consumer-rules.pro")
        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_static")
            }
        }
        // Mêmes architectures que l'application
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    externalNativeBuild {
        cmake {
            version = "3.22.1"
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
}

dependencies {
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}
