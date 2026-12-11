plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    id("org.jetbrains.kotlin.plugin.compose")
    alias(libs.plugins.ksp)
    alias(libs.plugins.sentry.android)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.roborazzi)
}

val appVersionName = (findProperty("versionName") as String?) ?: "0.0.0-dev"
val appVersionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1

val sentryDsn = (findProperty("sentryDsn") as String?) ?: ""
val sentryAuthToken: String? = System.getenv("SENTRY_AUTH_TOKEN")
val sentryProjectId = sentryDsn.trimEnd('/').substringAfterLast('/', "").takeIf { it.isNotEmpty() && it.all(Char::isDigit) }

val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")

android {
    namespace = "dev.mateux.caparao"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "dev.mateux.caparao"
        minSdk = 31
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["applicationClass"] = ".CaparaoApplication"
        manifestPlaceholders["widgetProviderEnabled"] = "true"
        buildConfigField("String", "SENTRY_DSN", "\"$sentryDsn\"")
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["applicationClass"] = ".DebugCaparaoApplication"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
        create("nonMinifiedRelease") {
            isDebuggable = false
            isMinifyEnabled = false
            isShrinkResources = false
            isProfileable = true
            manifestPlaceholders["applicationClass"] = ".DebugCaparaoApplication"
            manifestPlaceholders["widgetProviderEnabled"] = "false"
            signingConfig = signingConfigs.getByName("debug")
        }
        create("benchmarkRelease") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            isDebuggable = false
            isProfileable = true
            manifestPlaceholders["applicationClass"] = ".DebugCaparaoApplication"
            manifestPlaceholders["widgetProviderEnabled"] = "false"
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    sourceSets {
        getByName("nonMinifiedRelease").java.srcDir("src/debug/java")
        getByName("nonMinifiedRelease").kotlin.srcDir("src/debug/java")
        getByName("benchmarkRelease").java.srcDir("src/debug/java")
        getByName("benchmarkRelease").kotlin.srcDir("src/debug/java")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets["debug"].assets.srcDir("src/test/resources")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED", "--add-opens=java.base/java.io=ALL-UNNAMED")
            if (!providers.gradleProperty("screens").isPresent) it.filter.excludeTestsMatching("*CaptureTest")
            it.maxParallelForks = providers.gradleProperty("caparao.testForks").orNull?.toInt() ?: (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
            providers.gradleProperty("screenTests.slowQueryMs").orNull?.let { delay -> it.systemProperty("screenTests.slowQueryMs", delay) }
        }
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        baseline = file("lint-baseline.xml")
        lintConfig = file("lint.xml")
    }
}

sentry {
    autoInstallation {
        enabled.set(false)
    }
    telemetry.set(false)
    tracingInstrumentation {
        enabled.set(false)
    }
    includeSourceContext.set(false)
    includeProguardMapping.set(sentryAuthToken != null)
    autoUploadProguardMapping.set(sentryAuthToken != null)
    sentryAuthToken?.let { authToken.set(it) }
    System.getenv("SENTRY_ORG")?.takeIf { it.isNotBlank() }?.let { org.set(it) }
    (System.getenv("SENTRY_PROJECT")?.takeIf { it.isNotBlank() } ?: sentryProjectId)?.let { projectName.set(it) }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    lintChecks(libs.compose.lint.checks)
    constraints {
        implementation(libs.concurrent.futures.ktx)
    }
    implementation(libs.activity.compose)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.core.ktx)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.savedstate)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime)
    implementation(libs.sentry.android.core)
    implementation(libs.profileinstaller)

    implementation(project(":brew"))
    implementation(project(":model"))
    implementation(project(":wearlink"))
    implementation(libs.play.services.wearable)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.wear.remote.interactions)
    implementation(libs.fragment)

    testImplementation(libs.junit4)
    testImplementation(testFixtures(project(":brew")))
    testImplementation(libs.json)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.espresso.core)

    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.espresso.core)
    debugImplementation(libs.compose.ui.test.manifest)

    baselineProfile(project(":baselineprofile"))
}

baselineProfile {
    saveInSrc = true
}

kotlin {
    compilerOptions {
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    }
}

tasks.register<Test>("jvmUnitTest") {
    description = "Runs the unit tests that need no Robolectric."
    group = "verification"
    val unitTests = tasks.named<Test>("testDebugUnitTest").get()
    testClassesDirs = unitTests.testClassesDirs
    classpath = unitTests.classpath
    jvmArgs(unitTests.jvmArgs)
    javaLauncher.set(unitTests.javaLauncher)
    useJUnit { excludeCategories("dev.mateux.caparao.RobolectricTest") }
    maxParallelForks = unitTests.maxParallelForks
}
