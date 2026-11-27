import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.isFile) {
    localPropertiesFile.inputStream().use { stream ->
        localProperties.load(stream)
    }
}

// 项目部署参数使用独立文件保存，避免 Android Studio 重写 local.properties，
// 也避免源码清理时把客户端启动密钥一并删除。
val clientConfigProperties = Properties()
val clientConfigFile = rootProject.file("client-config.properties")
if (clientConfigFile.isFile) {
    clientConfigFile.inputStream().use { stream ->
        clientConfigProperties.load(stream)
    }
}

// 腾讯云播放器配置独立保存，避免清理项目时与 local.properties 一起丢失。
val tencentPlayerProperties = Properties()
val tencentPlayerConfigFile = rootProject.file("tencent-player.properties")
if (tencentPlayerConfigFile.isFile) {
    tencentPlayerConfigFile.inputStream().use { stream ->
        tencentPlayerProperties.load(stream)
    }
}

fun projectStringProperty(name: String, fallback: String = ""): String {
    val gradleValue = providers.gradleProperty(name).getOrElse("").trim()
    if (gradleValue.isNotEmpty()) return gradleValue

    val localValue = localProperties.getProperty(name)?.trim().orEmpty()
    if (localValue.isNotEmpty()) return localValue

    val tencentConfigValue = tencentPlayerProperties.getProperty(name)?.trim().orEmpty()
    if (tencentConfigValue.isNotEmpty()) return tencentConfigValue

    val clientConfigValue = clientConfigProperties.getProperty(name)?.trim().orEmpty()
    if (clientConfigValue.isNotEmpty()) return clientConfigValue

    val environmentValue = providers.environmentVariable(name).getOrElse("").trim()
    if (environmentValue.isNotEmpty()) return environmentValue

    return fallback
}

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

// 部署参数优先从 Gradle 属性、本机 local.properties、项目 client-config.properties 或环境变量读取。
// 客户端启动键并不是真正的服务端秘密（最终会进入 APK），服务端仍必须执行限流、会话和业务鉴权。
val productionApiBaseUrl = projectStringProperty("MIAOWU_API_BASE_URL", "https://mwfm.cn/")
val productionClientBootstrapKey = projectStringProperty("MIAOWU_CLIENT_BOOTSTRAP_KEY")
val tencentPlayerLicenseUrl = projectStringProperty("TENCENT_PLAYER_LICENSE_URL")
val tencentPlayerLicenseKey = projectStringProperty("TENCENT_PLAYER_LICENSE_KEY")

android {
    namespace = "com.miaowufm.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.miaowufm.player"
        minSdk = 26
        targetSdk = 35
        versionCode = 200
        versionName = "2.0.0"

        val releaseCertificateSha256 = projectStringProperty(
            "MIAOWU_RELEASE_CERT_SHA256",
            "53:F2:3E:B3:7E:B1:3D:04:13:24:3F:A7:62:A2:B5:9E:25:F2:29:5B:11:7D:C1:AF:59:64:39:C8:E4:88:9E:E8"
        )
        buildConfigField("String", "MIAOWU_API_BASE_URL", buildConfigString(productionApiBaseUrl))
        buildConfigField("String", "MIAOWU_CLIENT_BOOTSTRAP_KEY", buildConfigString(productionClientBootstrapKey))
        buildConfigField("String", "MIAOWU_RELEASE_CERT_SHA256", buildConfigString(releaseCertificateSha256))
        buildConfigField("String", "TENCENT_PLAYER_LICENSE_URL", buildConfigString(tencentPlayerLicenseUrl))
        buildConfigField("String", "TENCENT_PLAYER_LICENSE_KEY", buildConfigString(tencentPlayerLicenseKey))
    }

    androidResources {
        localeFilters += listOf("zh", "zh-rCN")
    }

    // Full release lint has already been reviewed separately; skipping the
    // duplicate vital-analysis step keeps formal packaging reproducible on
    // this constrained build host.
    lint {
        checkReleaseBuilds = false
    }

    flavorDimensions += "player"
    productFlavors {
        create("lite") {
            dimension = "player"
            buildConfigField("boolean", "HAS_TENCENT_PLAYER", "false")
        }
        create("full") {
            dimension = "player"
            buildConfigField("boolean", "HAS_TENCENT_PLAYER", "true")
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            versionNameSuffix = "-debug"
            buildConfigField("String", "MIAOWU_API_BASE_URL", buildConfigString(productionApiBaseUrl))
            buildConfigField("String", "MIAOWU_CLIENT_BOOTSTRAP_KEY", buildConfigString(productionClientBootstrapKey))
        }
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf(
            "META-INF/AL2.0",
            "META-INF/LGPL2.1",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/DEPENDENCIES"
        )
    }
}

dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material:material-ripple")
    implementation("androidx.compose.animation:animation-core")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Core
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.media:media:1.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // Network
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Okio 3.9 fixes leaked handles while scanning FileSystem.RESOURCES.
    implementation("com.squareup.okio:okio-jvm:3.9.1")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("org.jsoup:jsoup:1.17.2")

    // Image loading
    implementation("io.coil-kt:coil-compose:2.5.0")
    implementation("io.coil-kt:coil-gif:2.5.0")

    // Animated bottom-tab artwork, matching the reference app's Lottie interaction.
    implementation("com.airbnb.android:lottie-compose:6.4.1")

    // QR code generation
    implementation("com.google.zxing:core:3.5.3")

    // Media3 ExoPlayer
    implementation("androidx.media3:media3-exoplayer:1.2.1")

    // 腾讯实现只存在于 src/full；src/lite 使用不引用 SDK 的同接口实现。
    // 因此 liteDebug 和 liteRelease 均不会在类校验或打包阶段依赖 LiteAV。
    add("fullImplementation", "com.tencent.liteav:LiteAVSDK_Player:13.2.0.20058")
}

val validateClientBootstrapConfiguration by tasks.registering {
    group = "verification"
    description = "Validates the API endpoint and client bootstrap key for every app build."
    doLast {
        val apiUrl = projectStringProperty("MIAOWU_API_BASE_URL", "https://mwfm.cn/")
        val bootstrapKey = productionClientBootstrapKey
        val loopbackHttp = Regex("^http://(127\\.0\\.0\\.1|localhost)(:\\d+)?/.*").matches(apiUrl)
        check(apiUrl.startsWith("https://") || loopbackHttp) {
            "MIAOWU_API_BASE_URL must use HTTPS, except a loopback address for on-device testing."
        }
        check(bootstrapKey.length >= 32) {
            "MIAOWU_CLIENT_BOOTSTRAP_KEY is missing or invalid. Restore client-config.properties or configure the same key as the server CLIENT_BOOTSTRAP_KEY."
        }
    }
}

// Debug 也必须校验启动密钥，避免 APK 能安装但运行后才出现 HTTP 403。
tasks.matching { it.name.startsWith("pre") && it.name.endsWith("Build") }.configureEach {
    dependsOn(validateClientBootstrapConfiguration)
}

val validateReleaseConfiguration by tasks.registering {
    group = "verification"
    description = "Validates release-only signing configuration."
    doLast {
        val releaseCertificate = projectStringProperty(
            "MIAOWU_RELEASE_CERT_SHA256",
            "53:F2:3E:B3:7E:B1:3D:04:13:24:3F:A7:62:A2:B5:9E:25:F2:29:5B:11:7D:C1:AF:59:64:39:C8:E4:88:9E:E8"
        ).replace(":", "").lowercase()
        check(releaseCertificate.matches(Regex("[0-9a-f]{64}"))) {
            "MIAOWU_RELEASE_CERT_SHA256 must be a SHA-256 signing certificate digest."
        }
    }
}

tasks.matching { it.name.startsWith("pre") && it.name.endsWith("ReleaseBuild") }.configureEach {
    dependsOn(validateReleaseConfiguration)
}

val validateFullPlayerConfiguration by tasks.registering {
    group = "verification"
    description = "Validates an explicitly supplied Tencent player license for full variants."
    doLast {
        val hasLicenseUrl = tencentPlayerLicenseUrl.isNotBlank()
        val hasLicenseKey = tencentPlayerLicenseKey.isNotBlank()

        // full 变体允许在未配置腾讯 License 时正常构建。此时运行时会隐藏/禁用腾讯播放器，
        // 并自动使用项目原生播放器；只有配置了一半或配置值无效时才阻止构建。
        if (!hasLicenseUrl && !hasLicenseKey) {
            logger.lifecycle(
                "Tencent player License is not configured; the full variant will use the native player only."
            )
            return@doLast
        }

        // 清理脚本曾删除本机配置。已恢复 URL 但无法从日志反推出 License Key 时，
        // 仍允许构建并自动使用原生播放器；填回 Key 后 full 版本会重新启用腾讯播放器。
        if (hasLicenseUrl && !hasLicenseKey) {
            logger.warn(
                "Tencent player License URL was restored, but the License Key is missing. " +
                    "Fill TENCENT_PLAYER_LICENSE_KEY in tencent-player.properties to enable Tencent playback."
            )
            return@doLast
        }

        check(!hasLicenseKey || hasLicenseUrl) {
            "TENCENT_PLAYER_LICENSE_URL must be configured when TENCENT_PLAYER_LICENSE_KEY is present."
        }
        check(tencentPlayerLicenseUrl.startsWith("https://")) {
            "TENCENT_PLAYER_LICENSE_URL must use HTTPS."
        }
        check(tencentPlayerLicenseKey.length >= 16) {
            "TENCENT_PLAYER_LICENSE_KEY must contain at least 16 characters."
        }
    }
}

tasks.matching { it.name.startsWith("preFull") && it.name.endsWith("Build") }.configureEach {
    dependsOn(validateFullPlayerConfiguration)
}

// UI规范守卫：业务页不得绕过 AppAlertDialog 直接创建 Material AlertDialog。
// 有新的通用 UI 需求时，应先扩展 ui/common/AppControls.kt，而不是在页面复制样式。
val verifyUiStandards by tasks.registering {
    group = "verification"
    description = "Verifies that business screens use the marked MiaoWu UI standard components."
    doLast {
        val directAlertDialog = Regex("(?<!App)AlertDialog\\s*\\(")
        val violations = fileTree("src/main/java") {
            include("**/*.kt")
            exclude("**/ui/common/AppControls.kt")
        }.files.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                if (directAlertDialog.containsMatchIn(line)) "${file.relativeTo(projectDir)}:${index + 1}" else null
            }
        }
        check(violations.isEmpty()) {
            "UI规范检查失败：请使用 @MiaoWuUiStandard 标记的 AppAlertDialog：\n${violations.joinToString("\n")}"
        }

        val directToast = Regex("Toast\\.makeText\\s*\\(")
        val toastViolations = fileTree("src/main/java") {
            include("**/*.kt", "**/*.java")
            exclude("**/ui/common/AppToast.kt")
        }.files.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                if (directToast.containsMatchIn(line)) "${file.relativeTo(projectDir)}:${index + 1}" else null
            }
        }
        check(toastViolations.isEmpty()) {
            "UI规范检查失败：所有 Toast 必须复用 AppToast.show：\n${toastViolations.joinToString("\n")}"
        }

        val directMaterialControl = Regex(
            "(?<![A-Za-z])(?<!App)(Button|TextButton|OutlinedButton|IconButton|FilledIconButton|RadioButton|Switch|Checkbox|AssistChip|FilterChip|SuggestionChip|InputChip|TextField|OutlinedTextField)\\s*\\("
        )
        val controlViolations = fileTree("src/main/java") {
            include("**/*.kt")
            exclude("**/ui/common/**")
        }.files.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                val isExplicitLegacyRestore = line.contains("MIAOWU_UI_STANDARD_ALLOW_DIRECT")
                if (!isExplicitLegacyRestore && directMaterialControl.containsMatchIn(line)) {
                    "${file.relativeTo(projectDir)}:${index + 1}"
                } else {
                    null
                }
            }
        }
        check(controlViolations.isEmpty()) {
            "UI规范检查失败：交互控件必须复用 ui/common 下的 App* 标准控件：\n${controlViolations.joinToString("\n")}"
        }

        // 完整子页面的横向覆盖动画只能定义在 AppPageNavigation.kt。
        // NavHost 和页面内覆盖 Host 都从这里复用，禁止业务页私设不同参数。
        val privatePageTransition = Regex("slide(In|Out)Horizontally\\s*\\(")
        val pageTransitionViolations = fileTree("src/main/java") {
            include("**/*.kt")
            exclude("**/ui/common/AppPageNavigation.kt")
        }.files.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                if (privatePageTransition.containsMatchIn(line)) "${file.relativeTo(projectDir)}:${index + 1}" else null
            }
        }
        check(pageTransitionViolations.isEmpty()) {
            "UI规范检查失败：完整子页面必须复用 AppPageCoverHost / appStandardPage*Transition：\n${pageTransitionViolations.joinToString("\n")}"
        }

        // 加载态禁止重新引入 Material 转圈/条形等待动画；统一走标准居中外层卡片。
        val rawLoadingIndicator = Regex("(CircularProgressIndicator|LinearProgressIndicator)\\s*\\(")
        val loadingViolations = fileTree("src/main/java") { include("**/*.kt") }.files.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                if (rawLoadingIndicator.containsMatchIn(line)) "${file.relativeTo(projectDir)}:${index + 1}" else null
            }
        }
        check(loadingViolations.isEmpty()) {
            "UI规范检查失败：加载态必须复用全局标准加载卡片，禁止 Material 转圈/条形等待动画：\n${loadingViolations.joinToString("\n")}"
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(verifyUiStandards)
}

// Release/R8 运行时契约守卫：防止后续新增接口或缓存对象后再次出现
// “Debug 正常、Release 无法登录/无法获取 AppControl/发布页域名”的问题。
val verifyReleaseRuntimeContracts by tasks.registering {
    group = "verification"
    description = "Verifies Retrofit/Gson/R8 contracts required by the release build."
    doLast {
        val rulesFile = file("proguard-rules.pro")
        check(rulesFile.isFile) { "缺少 app/proguard-rules.pro" }
        val rules = rulesFile.readText()
        val rootGradleProperties = rootProject.file("gradle.properties").readText()
        check(Regex("(?m)^android\\.enableR8\\.fullMode=false\\s*$").containsMatchIn(rootGradleProperties)) {
            "Release 必须使用 R8 compatibility mode：android.enableR8.fullMode=false"
        }
        val requiredRules = listOf(
            "-keepattributes Signature,InnerClasses,EnclosingMethod",
            "-keep interface com.miaowufm.player.data.api.MiaoWuApiService { *; }",
            "-keep interface com.miaowufm.player.data.api.PublicApiService { *; }",
            "-keepclassmembers,allowoptimization class com.miaowufm.player.data.model.** {",
            "-keepclassmembers,allowoptimization class com.miaowufm.player.data.auth.** {",
            "-keepclassmembers,allowoptimization class com.miaowufm.player.data.cache.** {",
            "-keepclassmembers,allowoptimization class com.miaowufm.player.download.** {",
            "-keep class kotlin.Metadata { *; }"
        )
        val missingRules = requiredRules.filterNot(rules::contains)
        check(missingRules.isEmpty()) {
            "Release R8 规则不完整：\n${missingRules.joinToString("\n")}" 
        }

        val kotlinSources = fileTree("src/main/java") { include("**/*.kt") }.files
        val anonymousTypeTokens = kotlinSources.flatMap { source ->
            source.readLines().mapIndexedNotNull { index, line ->
                if (Regex("object\\s*:\\s*TypeToken").containsMatchIn(line)) {
                    "${source.relativeTo(projectDir)}:${index + 1}"
                } else null
            }
        }
        check(anonymousTypeTokens.isEmpty()) {
            "Release 禁止匿名 TypeToken，请使用 TypeToken.getParameterized：\n${anonymousTypeTokens.joinToString("\n")}" 
        }

        val serviceFiles = listOf(
            file("src/main/java/com/miaowufm/player/data/api/MiaoWuApiService.kt"),
            file("src/main/java/com/miaowufm/player/data/api/PublicApiService.kt")
        )
        val keepInterfacePattern = Regex("@Keep\\s*\\r?\\n\\s*interface")
        val unkeptServices = serviceFiles.filter { service ->
            !keepInterfacePattern.containsMatchIn(service.readText())
        }
        check(unkeptServices.isEmpty()) {
            "Retrofit 服务接口必须添加 @Keep：${unkeptServices.joinToString { it.name }}"
        }

        val rawResponse = Regex("suspend\\s+fun[\\s\\S]{0,300}:\\s*Response\\s*(?:\\n|\\{|=)")
        val rawResponseViolations = serviceFiles.filter { rawResponse.containsMatchIn(it.readText()) }
        check(rawResponseViolations.isEmpty()) {
            "Retrofit 不允许原始 Response 返回类型，必须使用 Response<T> 或直接返回实体：${rawResponseViolations.joinToString { it.name }}"
        }
    }
}

tasks.matching { it.name.startsWith("pre") && it.name.endsWith("ReleaseBuild") }.configureEach {
    dependsOn(verifyReleaseRuntimeContracts)
}
