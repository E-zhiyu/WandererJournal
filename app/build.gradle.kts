plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    kotlin("plugin.serialization") version "2.5.0"
    id("com.google.protobuf")
}

android {
    namespace = "com.wanderer.journal"
    compileSdk = 37

    // 从 App Bundle 安装后也能离线切换全部应用语言。
    @Suppress("UnstableApiUsage")
    bundle.language.enableSplit = false

    // 配置构建分包 (ABI Split)
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }

    defaultConfig {
        applicationId = "com.wanderer.journal"
        minSdk = 28
        targetSdk = 37
        versionCode = 58
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        getByName("debug") {
            resValue("string", "app_name", "漫游者日记(调试)")
            applicationIdSuffix = ".test"
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        buildFeatures {
            resValues = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    compileSdkMinor = 2
}

// 指定中文时，系统语言（例如英文）仍会排在无语言限定的默认资源之前。
// 构建时给默认中文文案生成显式的 zh 资源，避免维护两份中文翻译。
abstract class GenerateChineseResources : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val strings: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val target = outputDirectory.file("values-zh/strings.xml").get().asFile
        strings.get().asFile.copyTo(target, overwrite = true)
    }
}

androidComponents.onVariants { variant ->
    val source = layout.projectDirectory.file("src/main/res/values/strings.xml")
    val task = tasks.register<GenerateChineseResources>(
        "generate${variant.name.replaceFirstChar { it.uppercaseChar() }}ChineseResources"
    ) {
        description = "generateChineseResources"
        strings.set(source)
    }
    variant.sources.res?.addGeneratedSourceDirectory(task, GenerateChineseResources::outputDirectory)
}

// 告诉 Room 将数据库架构导出到指定的 JSON 文件中
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:4.36.2"
    }
    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                create("java") {
                    option("lite")
                }
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)         // 应用语言及 Android 12 及以下版本的语言偏好存储
    implementation(libs.androidx.fragment)          // BiometricPrompt 的 FragmentActivity 宿主
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.foundation.layout)
    implementation(libs.activity.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    implementation(libs.work.runtime)                // 自动任务执行
    implementation(libs.biometric)                   // 生物验证依赖
    implementation(libs.room.runtime)                // Room 核心库
    ksp(libs.room.compiler)                          // Room 的 KSP 注解处理器
    implementation(libs.androidx.room.room.ktx)      // Room 的 Kotlin 支持
    implementation(libs.documentfile)                // 用于解析SAF 返回的指向本地文件的 Uri
    implementation(libs.lifecycle.process)           // 生命周期监听
    implementation(libs.devicecompat)                // 系统判断
    implementation(libs.xxpermissions)               // 权限申请框架

    //以下为 Compose 专用依赖
    // 引入 BOM
    implementation(platform(libs.compose.bom))

    // Compose 核心与 UI 库
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    debugImplementation(libs.ui.tooling)
    debugImplementation(libs.ui.test.manifest)

    // ViewModel 与 Lifecycle 对接 Compose
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)

    implementation(libs.material3)              // Material 3 设计系统
    implementation(libs.material.icons.core)    // Material 3 图标系统
    implementation(libs.activity.compose)       // Activity 集成 Compose
    implementation(libs.navigation3.runtime)    // Navigation 3：返回栈与 Entry 提供器
    implementation(libs.navigation3.ui)         // Navigation 3：NavDisplay 容器
    implementation(libs.lifecycle.viewmodel.navigation3) // Navigation 3：每个 Entry 独立的 ViewModelStore
    implementation(libs.coil.compose)           // Compose 专用的图片加载库（替代 Glide）
    implementation(libs.me.saket.telephoto.zoomable.image.coil3) // 可缩放的 Coil 图片显示辅助库
    implementation(libs.datastore.preferences4) // 取代 SharedPreference 的简单数据存储API
    implementation(libs.protobuf.javalite)      // proto 依赖(搭配 datastore)
    implementation(libs.kotlinx.serialization.json) // Kotlin Json 反序列化
    implementation(libs.github.markdown.renderer)   // Markdown 渲染
    implementation(libs.constraintlayout.compose)   // ConstraintLayout 布局管理器
    implementation(libs.dev.haze)               // 毛玻璃模糊核心
    implementation(libs.dev.haze.blur)          // 毛玻璃模糊效果
}
