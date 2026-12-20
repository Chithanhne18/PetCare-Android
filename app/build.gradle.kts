import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProps = Properties()
val localPropsFile = rootProject.file("local.properties")
if (localPropsFile.exists()) {
    localPropsFile.inputStream().use { localProps.load(it) }
}

val openWeatherApiKey = localProps.getProperty("OPENWEATHER_API_KEY", "").trim().replace("\"", "\\\"")
val geminiApiKey = localProps.getProperty("GEMINI_API_KEY", "").trim().replace("\"", "\\\"")
val smtpHost = localProps.getProperty("SMTP_HOST", "smtp.gmail.com").trim().replace("\"", "\\\"")
val smtpPort = localProps.getProperty("SMTP_PORT", "465").trim().toIntOrNull() ?: 465
val smtpUser = localProps.getProperty("SMTP_USER", "").trim().replace("\"", "\\\"")
val smtpPass = localProps.getProperty("SMTP_PASS", "").trim().replace("\"", "\\\"")

android {
    namespace = "com.example.petcare"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.petcare"
        minSdk = 27
        targetSdk = 37
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "OPENWEATHER_API_KEY", "\"$openWeatherApiKey\"")
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiApiKey\"")
        buildConfigField("String", "SMTP_HOST", "\"$smtpHost\"")
        buildConfigField("int", "SMTP_PORT", "$smtpPort")
        buildConfigField("String", "SMTP_USER", "\"$smtpUser\"")
        buildConfigField("String", "SMTP_PASS", "\"$smtpPass\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.volley)
    implementation(libs.picasso)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
