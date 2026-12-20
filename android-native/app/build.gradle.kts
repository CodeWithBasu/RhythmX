import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.services)
}

val rootDotEnv = Properties().apply {
  val f = rootProject.file("../.env")
  if (f.exists()) f.inputStream().use(::load)
}
fun envOrDotEnv(key: String, fallback: String = ""): String =
  (System.getenv(key) ?: rootDotEnv.getProperty(key) ?: fallback).trim().trim('"').trim('\'')

val keystoreProps = Properties().apply {
  val f = rootProject.file("keystore.properties")
  if (f.exists()) f.inputStream().use(::load)
}
val releaseStorePath: String? = System.getenv("ANDROID_KEYSTORE_PATH") ?: keystoreProps.getProperty("storeFile")
val releaseStorePassword: String? = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: keystoreProps.getProperty("storePassword")
val releaseKeyAlias: String? = System.getenv("ANDROID_KEYSTORE_ALIAS") ?: keystoreProps.getProperty("keyAlias") ?: System.getenv("ANDROID_KEY_ALIAS")
val releaseKeyPassword: String? = System.getenv("ANDROID_KEY_PASSWORD") ?: keystoreProps.getProperty("keyPassword")

android {
  namespace = "com.rhythmx.app"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.rhythmx.app"
    minSdk = 24
    targetSdk = 36
    versionCode = 29
    versionName = "3.2.0"

    ndk {
      abiFilters += listOf("arm64-v8a", "armeabi-v7a")
    }

    buildConfigField("String", "API_BASE_URL", "\"${envOrDotEnv("NEXT_PUBLIC_BASE_URL", "https://rhythm-x.vercel.app")}\"")
    buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"${envOrDotEnv("NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME", "dlmpk5juu")}\"")
    buildConfigField("String", "CLOUDINARY_UPLOAD_PRESET", "\"${envOrDotEnv("NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET", "rhythmx_unsigned")}\"")
    buildConfigField("String", "PUSHER_KEY", "\"${envOrDotEnv("NEXT_PUBLIC_PUSHER_KEY", "")}\"")
    buildConfigField("String", "PUSHER_CLUSTER", "\"${envOrDotEnv("NEXT_PUBLIC_PUSHER_CLUSTER", "ap2")}\"")
  }

  signingConfigs {
    create("release") {
      if (!releaseStorePath.isNullOrBlank() && file(releaseStorePath).exists()) {
        storeFile = file(releaseStorePath)
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      }
    }
  }

  flavorDimensions += "distribution"
  productFlavors {
    create("direct") {
      dimension = "distribution"
      buildConfigField("boolean", "ALLOW_SELF_UPDATE_APK", "true")
      buildConfigField("boolean", "ENABLE_DIRECT_SCRAPER", "true")
    }
    create("play") {
      dimension = "distribution"
      buildConfigField("boolean", "ALLOW_SELF_UPDATE_APK", "false")
      buildConfigField("boolean", "ENABLE_DIRECT_SCRAPER", "false")
    }
  }

  buildTypes {
    release {
      isDebuggable = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (!releaseStorePath.isNullOrBlank() && file(releaseStorePath).exists()) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    jniLibs {
      // Compress ONNX Runtime native libs inside direct-distribution APK (~64 MB -> ~20 MB)
      useLegacyPackaging = true
    }
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

composeCompiler {
  stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_stability.conf"))
}

gradle.taskGraph.whenReady {
  val buildingReleaseArtifact = allTasks.any { task ->
    task.project == project &&
      (task.name.startsWith("assemble") || task.name.startsWith("bundle")) &&
      task.name.endsWith("Release")
  }
  if (buildingReleaseArtifact) {
    val storeOk = !releaseStorePath.isNullOrBlank() &&
      file(releaseStorePath).exists() &&
      !releaseStorePassword.isNullOrBlank() &&
      !releaseKeyAlias.isNullOrBlank() &&
      !releaseKeyPassword.isNullOrBlank()
    if (!storeOk) {
      throw GradleException(
        "Refusing to build an unsigned Release APK/AAB. Configure android-native/keystore.properties or ANDROID_KEYSTORE_* env variables.",
      )
    }
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.activity.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons)
  debugImplementation(libs.androidx.compose.ui.tooling)

  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.palette.ktx)
  implementation(libs.coil.compose)
  implementation(libs.haze)

  implementation(libs.okhttp)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.onnxruntime.android)

  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.google.identity.googleid)

  testImplementation(libs.junit)
}
