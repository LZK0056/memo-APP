plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.rjgc.memo"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.rjgc.memo"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.4.9.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    
    applicationVariants.all {
        val variant = this
        variant.outputs.all {
            val versionName = variant.versionName
            val buildType = variant.buildType.name
            val outputFileName = "memo-v${versionName}-${buildType}.apk"
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName = outputFileName
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}