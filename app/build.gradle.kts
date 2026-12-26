plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.somaflo.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.somaflo.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources {
        noCompress += "litertlm"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

val bundledModel = layout.projectDirectory.file("src/main/assets/somaflo-model.litertlm")
if (providers.gradleProperty("requireBundledModel").orNull == "true") {
    val verifyBundledModel by tasks.registering {
        doLast {
            check(bundledModel.asFile.isFile && bundledModel.asFile.length() > 0L) {
                "The bundled model is missing. Download the licensed Gemma model before packaging the APK."
            }
        }
    }
    tasks.named("preBuild").configure {
        dependsOn(verifyBundledModel)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.08.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.1")
}
