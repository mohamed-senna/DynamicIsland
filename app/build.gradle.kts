import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.mohamed.dynamicisland"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mohamed.dynamicisland"
        minSdk = 29          // من أندرويد 10 — كل حاجة أحدث محمية بـ Build.VERSION.SDK_INT
        targetSdk = 35
        versionCode = 5
        versionName = "1.3.1"
    }

    // مفتاح التوقيع: بيتعمل مرة واحدة بـ make_release.bat ويتحفظ في keystore.properties (مش بيترفع على GitHub)
    val ksFile = rootProject.file("keystore.properties")
    val ks = Properties().apply { if (ksFile.exists()) ksFile.inputStream().use { load(it) } }
    signingConfigs {
        if (ksFile.exists()) {
            create("release") {
                storeFile = rootProject.file(ks.getProperty("storeFile"))
                storePassword = ks.getProperty("storePassword")
                keyAlias = ks.getProperty("keyAlias")
                keyPassword = ks.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // تصغير الحجم (R8) — مهم عشان متاجر زي IzzyOnDroid ليها حد أقصى للحجم
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (ksFile.exists()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    // الفحص اتعمل في نسخة التجربة — نقفله في نسخة النشر عشان تبقى أسرع
    lint {
        checkReleaseBuilds = false
        abortOnError = false
        // check_compat.bat: أي استدعاء أحدث من أندرويد 10 من غير حماية = خطأ
        error += "NewApi"
        textReport = true
        textOutput = file("build/reports/lint-compat.txt")
    }

    // F-Droid / IzzyOnDroid بيرفضوا الـ APK لو فيه بلوك معلومات المكتبات المشفّر
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.palette:palette-ktx:1.0.0")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
