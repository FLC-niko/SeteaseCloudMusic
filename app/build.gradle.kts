import java.io.File
import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)

    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

android {
    namespace = "com.example.seteasecloudmusic"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.setease.cloudmusic"
        minSdk = 29
        targetSdk = 36
        versionCode = 3
        versionName = "0.1.0-beta.3"
        buildConfigField("String", "BASE_URL", "\"http://57.158.26.135:3000/\"")
        buildConfigField("String", "BACKUP_BASE_URL", "\"http://104.214.177.182:3000/\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystoreProps = Properties().apply {
        providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
            .asText
            .orNull
            ?.let { load(StringReader(it)) }
    }

    fun signingValue(propKey: String, envKey: String): String? =
        providers.environmentVariable(envKey).orNull?.takeIf { it.isNotBlank() }
            ?: keystoreProps.getProperty(propKey)?.trim()?.takeIf { it.isNotEmpty() }

    val releaseStorePath = signingValue("storeFile", "RELEASE_STORE_FILE")
    val releaseStorePassword = signingValue("storePassword", "RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = signingValue("keyAlias", "RELEASE_KEY_ALIAS")
    val releaseKeyPassword = signingValue("keyPassword", "RELEASE_KEY_PASSWORD")
    val releaseStoreFile = releaseStorePath?.let { path ->
        if (path.startsWith("~/")) {
            File(System.getProperty("user.home"), path.removePrefix("~/"))
        } else {
            rootProject.file(path)
        }
    }

    signingConfigs {
        if (
            releaseStoreFile != null &&
            releaseStoreFile.isFile &&
            releaseStorePassword != null &&
            releaseKeyAlias != null &&
            releaseKeyPassword != null
        ) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // 本机已配置正式签名时复用 release 签名，支持与 Release 包同包名直接覆盖安装并保留数据；
            // 未配置时自动回退默认 debug 签名，不影响其他开发者本地运行。
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        release {
            // P0：simpleperf 实测冷启动一半 CPU 烧在 ART 验 dex/链接/解释执行
            // （78MB dex、无 profile）。开 R8 + 资源收缩，方法数/包体先砍一刀；
            // 配合 Baseline Profile（:baselineprofile 生成）把剩余 verify 移到安装时。
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
        // Baseline Profile 生成目标：与 release 同构（R8 后代码），仅换 debug 签名以便装到设备上跑
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }
    
    packaging {
        jniLibs {
            // 解决 16KB 页面对齐警告
            useLegacyPackaging = true
        }
    }
}

dependencies {
    // 本地 aar 依赖
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.foundation.layout)
    implementation("androidx.window:window:1.5.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    
    // Retrofit 核心库（它会自动引入其依赖的 OkHttp 和 Okio 库）
    implementation(libs.retrofit)
    // Retrofit 的 GSON 转换器，用于 JSON 数据的序列化和反序列化
    implementation(libs.retrofit.converter.gson)
    // 本地二维码登录矩阵生成（纯 Java 轻量库）
    implementation(libs.zxing.core)
    
    // 实现协程相关依赖
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    
    // Liquid glass 实现相关库
    implementation("io.github.kyant0:backdrop:2.0.1")
    implementation("io.github.kyant0:shapes:1.2.0")

    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(platform(libs.androidx.compose.bom))

    // Compose 核心依赖
    implementation("androidx.compose.runtime:runtime")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation(libs.miuix.ui)
    implementation(libs.miuix.icons)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.squircle)
    
    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Lifecycle
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Android Studio Preview support
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // UI Tests
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui)

    implementation(libs.coil.compose)

    // Palette API for extracting dominant colors from album artwork
    implementation("androidx.palette:palette-ktx:1.0.0")

    // Baseline Profile 安装时转码为 AOT（P0）：无它则 baseline-prof.txt 只是个摆设
    implementation(libs.androidx.profileinstaller)

    //hilt依赖注入框架
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    // Hilt 2.59.2 的 hiltJavaCompileDebug 默认内置 kotlin-metadata-jvm 仅支持到 2.3.0，
    // 必须显式提升至 2.4.10 以解析高版本依赖产出的 Kotlin Metadata 2.4.0
    annotationProcessor("org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.10")

    // Hilt 与 Compose Navigation 集成（提供 hiltViewModel()）
    implementation(libs.androidx.hilt.navigation.compose)

    // 后台下载任务调度与音频元数据标签读写
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.jaudiotagger)
}
