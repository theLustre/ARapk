plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    // 保留Compose插件，后续如果不再需要Compose可以移除
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.myapplication"
    // 使用具体的 compileSdk 版本数字，而不是嵌套的 block
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        // 目前主界面采用基于布局文件的Activity，Compose暂不使用，如以后完全不用可设为false并移除相关依赖
        compose = true
    }
    
    packaging {
        resources {
            // 解决 META-INF 文件重复问题（support-v4 和 AndroidX 冲突）
            // 使用通配符排除所有 androidx.*.version 文件
            excludes += "/META-INF/androidx.*.version"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE"
            excludes += "/META-INF/LICENSE.txt"
            excludes += "/META-INF/license.txt"
            excludes += "/META-INF/NOTICE"
            excludes += "/META-INF/NOTICE.txt"
            excludes += "/META-INF/notice.txt"
            excludes += "/META-INF/ASL2.0"
            excludes += "/META-INF/*.kotlin_module"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation("androidx.appcompat:appcompat:1.6.1")
    // AndroidX Fragment（ArFragment 需要）
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    // 用于 ConstraintLayout 约束布局
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    
    // Sceneform 1.17.1 需要旧的 support-v4 库（必须保留 support-compat 以提供 SimpleArrayMap）
    // 只排除 versionedparcelable 和 drawerlayout，保留 support-compat
    implementation("com.android.support:support-v4:28.0.0") {
        exclude(group = "com.android.support", module = "versionedparcelable")
        exclude(group = "com.android.support", module = "drawerlayout")
    }
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // ===== ARCore + Sceneform（原型使用，适合作为课程实验） =====
    implementation("com.google.ar:core:1.35.0")
    implementation("com.google.ar.sceneform.ux:sceneform-ux:1.17.1")
    implementation("com.google.ar.sceneform:core:1.17.1")

    // ===== 网络与JSON（后续用于云端识别/实验）=====
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// 解决老的 support 库与 AndroidX 重复类冲突
// Jetifier 会自动转换旧的 support 库到 AndroidX，但仍需排除 versionedparcelable
configurations.all {
    exclude(group = "com.android.support", module = "versionedparcelable")
}