plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.nissingeppomusic"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.nissingeppomusic"
        minSdk = 26
        targetSdk = 37
        versionCode = 1174
        versionName = "0.2.167"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val ksPassword = System.getenv("KEYSTORE_PASSWORD")
        if (!ksPassword.isNullOrEmpty()) {
            create("unified") {
                storeFile = rootProject.file("Key.jks")
                storePassword = ksPassword
                keyAlias = System.getenv("KEY_ALIAS") ?: "key0"
                keyPassword = System.getenv("KEY_PASSWORD") ?: ksPassword
            }
        }
    }

    buildTypes {
        debug {
            val ksPassword = System.getenv("KEYSTORE_PASSWORD")
            if (!ksPassword.isNullOrEmpty()) {
                signingConfig = signingConfigs.getByName("unified")
            }
        }
        release {
            val ksPassword = System.getenv("KEYSTORE_PASSWORD")
            if (!ksPassword.isNullOrEmpty()) {
                signingConfig = signingConfigs.getByName("unified")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    // Kuromoji の2つの jar が同じ META-INF ファイルを含むため、重複分を除外する（M405fix）
    packaging {
        resources {
            excludes += "META-INF/CONTRIBUTORS.md"
            excludes += "META-INF/LICENSE.md"
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")
    implementation("androidx.media3:media3-session:1.11.1")
    implementation("androidx.media:media:1.7.0")
    // 読み仮名の推定（M405。IPADIC辞書同梱でオフライン動作）
    implementation("com.atilika.kuromoji:kuromoji-ipadic:0.9.0")
    // 中国語歌詞への拼音ルビ（M635）
    implementation("com.belerweb:pinyin4j:2.5.1")
    // タグ編集（M437。音声ファイルへの曲名・アーティスト名・アルバム名の書き込み）
    implementation("net.jthink:jaudiotagger:3.0.1")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}