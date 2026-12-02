import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.io.File

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.taaruf.app.idihit"
    minSdk = 24
    targetSdk = 36
    versionCode = 25
    versionName = "25.0"
    androidResources {
      localeFilters += listOf("ar", "en")
    }

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      isCrunchPngs = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Explicit pre-flight check for release signing credentials.
// Hooked ONLY into final signing/release packaging tasks so unit tests, lint,
// compileReleaseKotlin, minifyReleaseWithR8, and packageReleaseBundle still run in CI/dev
// environments without release signing secrets.
val defaultReleaseKeystorePath = "${rootDir.absolutePath}/my-upload-key.jks"
val verifyReleaseSigningConfig =
  tasks.register("verifyReleaseSigningConfig") {
    group = "verification"
    description = "Validates release upload keystore file and STORE_PASSWORD/KEY_PASSWORD env vars."
    val keystorePathProvider =
      providers.environmentVariable("KEYSTORE_PATH").orElse(defaultReleaseKeystorePath)
    val storePasswordProvider = providers.environmentVariable("STORE_PASSWORD")
    val keyPasswordProvider = providers.environmentVariable("KEY_PASSWORD")
    doLast {
      val keystoreFile = File(keystorePathProvider.get())
      val storePassword = storePasswordProvider.orNull
      val keyPassword = keyPasswordProvider.orNull

      val missing = mutableListOf<String>()
      if (!keystoreFile.exists() || !keystoreFile.isFile) {
        missing += "ملف مفتاح التوقيع غير موجود في المسار: ${keystoreFile.absolutePath} (اضبط KEYSTORE_PATH أو ضع my-upload-key.jks في جذر المشروع)"
      }
      if (storePassword.isNullOrBlank()) {
        missing += "متغير البيئة STORE_PASSWORD غير مضبوط أو فارغ"
      }
      if (keyPassword.isNullOrBlank()) {
        missing += "متغير البيئة KEY_PASSWORD غير مضبوط أو فارغ"
      }

      if (missing.isNotEmpty()) {
        throw GradleException(
          buildString {
            appendLine("فشل التحقق من إعدادات توقيع إصدار Google Play (release / keyAlias=\"upload\"):")
            missing.forEach { appendLine(" - $it") }
            append("يُمنع استخدام debugConfig في إصدار release. وفّر مفتاح الرفع ومتغيرات البيئة ثم أعد تشغيل bundleRelease.")
          },
        )
      }
    }
  }

tasks.configureEach {
  if (name in setOf("validateSigningRelease", "signReleaseBundle", "bundleRelease", "assembleRelease")) {
    dependsOn(verifyReleaseSigningConfig)
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  // implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
