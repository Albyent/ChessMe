import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val hasReleaseSigning = keystorePropertiesFile.isFile &&
    listOf("storeFile", "storePassword", "keyAlias", "keyPassword").all {
        !keystoreProperties.getProperty(it).isNullOrBlank()
    }

android {
    namespace = "com.chessme.app"
    compileSdk = libs.versions.androidSdk.get().toInt()
    compileSdkMinor = libs.versions.androidSdkMinor.get().toInt()
    defaultConfig {
        applicationId = "com.chessme.app"
        minSdk = 26
        targetSdk = libs.versions.androidSdk.get().toInt()
        versionCode = 6
        versionName = "3.0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                val rawPath = keystoreProperties.getProperty("storeFile").trim()
                val resolvedPath = if (rawPath.startsWith("~/")) {
                    System.getProperty("user.home") + rawPath.removePrefix("~")
                } else {
                    rawPath
                }
                storeFile = file(resolvedPath)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        aidl = false
        buildConfig = true
        shaders = false
    }

    packaging {
        jniLibs {
            // Stockfish runs as a child process from the package manager’s extracted nativeLibraryDir.
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core:chess"))
    implementation(project(":core:engine"))
    implementation(project(":core:coach"))
    implementation(project(":core:database"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:learn"))
    implementation(project(":feature:openings"))
    implementation(project(":feature:play"))
    implementation(project(":feature:analyze"))
    implementation(project(":feature:you"))

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
}

val verifyChessContent = tasks.register<Exec>("verifyChessContent") {
    workingDir(rootProject.projectDir)
    commandLine("python3", "scripts/content_gate.py")
}
val verifyStockfish = tasks.register<Exec>("verifyStockfish") {
    workingDir(rootProject.projectDir)
    commandLine("python3", "qa/check_stockfish_elf.py", "--directory", "core/engine/src/main/jniLibs")
}
tasks.named("preBuild").configure { dependsOn(verifyChessContent, verifyStockfish) }
