plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.widgetbox.app"
    compileSdk = 35          // 本机 SDK 只装了 android-35

    defaultConfig {
        applicationId = "com.widgetbox.app"
        minSdk = 26          // Android 8.0 起，覆盖绝大多数在用机型
        targetSdk = 34       // 保持 34：避免 Android 15 强制全屏 edge-to-edge 影响布局
        versionCode = 10
        versionName = "1.4.0"

        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            // V1 先不混淆，避免打包报错；后续需要瘦身时再开
            isMinifyEnabled = false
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Compose UI（设置页用）
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.navigation:navigation-compose:2.8.5")

    // 本地配置存储（套餐总量 / 背景样式 / 周期起始日）
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // 桌面小部件框架
    implementation("androidx.glance:glance-appwidget:1.1.1")

    // 古诗词：站点 HTML 解析
    implementation("org.jsoup:jsoup:1.17.2")

    // 古诗词：每日 0 点换诗的自续约任务
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
