plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val ngrokAndroid by configurations.creating {
    isTransitive = false
}
val ngrokArchive = providers.provider { zipTree(ngrokAndroid.singleFile) }
val ngrokLibraries = tasks.register<Sync>("extractNgrokLibraries") {
    from(ngrokArchive) { include("libngrok_java.so") }
    into(layout.buildDirectory.dir("generated/ngrok/jniLibs/arm64-v8a"))
}
val ngrokClasses = tasks.register<Jar>("packageNgrokClasses") {
    from(ngrokArchive) {
        include("com/ngrok/**", "native.properties")
        exclude("com/ngrok/Runtime*.class")
    }
    archiveFileName.set("ngrok-android.jar")
}

android {
    namespace = "id.siberllm.mobile"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.siberllm.mobile"
        minSdk = 29
        targetSdk = 35
        versionCode = 5
        versionName = "0.3.1"
        ndk { abiFilters += "arm64-v8a" }
    }
    buildFeatures { compose = true }
    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("generated/ngrok/jniLibs"))
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
tasks.named("preBuild") { dependsOn(ngrokLibraries) }
dependencies {
    ngrokAndroid("com.ngrok:ngrok-java-native:1.2.1:linux-android-aarch_64")
    implementation("com.ngrok:ngrok-java:1.2.1")
    implementation(files(ngrokClasses))
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    ksp("androidx.room:room-compiler:2.7.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250107")
}
