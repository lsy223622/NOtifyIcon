plugins {
    id("com.android.application") version "9.5.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}
System.getenv("ICON_BUILD")?.let { layout.buildDirectory.set(file(it)) }
android {
    namespace = "com.lsy223622.NOtifyIcon"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        minSdk = 35
        targetSdk = 37
        versionCode = 4
        versionName = "0.2.2"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    buildTypes.named("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    signingConfigs.getByName("debug") {
        System.getenv("ICON_KEY")?.let { storeFile = file(it); keyAlias = "debug" }
    }
}
dependencies {
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06")
}
