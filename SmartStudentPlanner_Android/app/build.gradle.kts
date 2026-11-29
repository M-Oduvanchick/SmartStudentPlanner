import java.net.URI

plugins {
    alias(libs.plugins.android.application)
}

val plannerApiUrl = providers.gradleProperty("plannerApiUrl").orElse("http://10.0.2.2:8000/")
val apiUrl = URI(plannerApiUrl.get().trim().trimEnd('/') + "/")
require(apiUrl.scheme in listOf("http", "https") && apiUrl.host != null &&
    apiUrl.userInfo == null && apiUrl.query == null && apiUrl.fragment == null) {
    "plannerApiUrl must be an HTTP(S) base URL without credentials, query or fragment"
}

android {
    buildFeatures {
        buildConfig = true
    }
    namespace = "ru.pstu.smartplanner"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "ru.pstu.smartplanner"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"${apiUrl.toASCIIString()}\"")
            manifestPlaceholders["plannerCleartext"] = (apiUrl.scheme == "http").toString()
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"${apiUrl.toASCIIString()}\"")
            manifestPlaceholders["plannerCleartext"] = "false"
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar)
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.work.runtime)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
}