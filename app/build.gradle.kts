plugins {
    id("com.android.application")
}

android {
    namespace = "com.touchless.studio.newappa2613e"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.touchless.studio.newappa2613e"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

dependencies {
    implementation(fileTree("libs") { include("*.jar") })
}
