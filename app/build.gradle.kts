import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.snitrix.snitify"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.snitrix.snitify"
        minSdk = 26
        targetSdk = 37
        versionCode = 11
        versionName = "11.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val localProps = Properties().apply {
            val propsFile = rootProject.file("local.properties")
            if (propsFile.exists()) propsFile.inputStream().use { load(it) }
        }
        fun optionalConfig(key: String): String =
            (localProps.getProperty(key) ?: System.getenv(key) ?: "")
                .trim()
                .replace("\"", "")

        buildConfigField("String", "SUPABASE_URL", "\"${optionalConfig("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${optionalConfig("SUPABASE_PUBLISHABLE_KEY")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${optionalConfig("GOOGLE_WEB_CLIENT_ID")}\"")
    }

    signingConfigs {
        create("release") {
            val keystoreFile = listOf(
                rootProject.file("../snitifykeystore"),
                rootProject.file("snitifykeystore"),
                file("snitifykeystore")
            ).firstOrNull { it.exists() } ?: rootProject.file("../snitifykeystore")
            storeFile = keystoreFile
            val localProps = Properties().apply {
                val f = rootProject.file("local.properties")
                if (f.exists()) f.inputStream().use { load(it) }
            }
            storePassword = (project.findProperty("SNITIFY_STORE_PASSWORD") as String?)
                ?: localProps.getProperty("SNITIFY_STORE_PASSWORD")
                ?: System.getenv("SNITIFY_STORE_PASSWORD")
            keyAlias = (project.findProperty("SNITIFY_KEY_ALIAS") as String?)
                ?: localProps.getProperty("SNITIFY_KEY_ALIAS")
                ?: System.getenv("SNITIFY_KEY_ALIAS")
            keyPassword = (project.findProperty("SNITIFY_KEY_PASSWORD") as String?)
                ?: localProps.getProperty("SNITIFY_KEY_PASSWORD")
                ?: System.getenv("SNITIFY_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(project(":innertube"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.timber)
    implementation(libs.coil.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    coreLibraryDesugaring(libs.desugaring)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.fragment:fragment-ktx:1.8.2")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.androidx.work.runtime)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}