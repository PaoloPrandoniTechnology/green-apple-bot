import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Gli indirizzi di casa stanno in local.properties, fuori da git: vedi README, «Preparare l'app».
val locale = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
val casaUrl = locale.getProperty("casa.url")?.trim()?.trimEnd('/')?.takeIf { it.startsWith("http") }
    ?: error("Manca l'indirizzo di Home Assistant: aggiungi a local.properties una riga come  casa.url=http://192.168.1.10:8123")
val memoriaUrl = locale.getProperty("memoria.url").orEmpty().trim().trimEnd('/')      // vuoto = il bot non ha memoria

// Stessa chiave di firma delle altre app di casa, in migrazione-debian/chiavi/ (fuori da git). Se non c'è si usa quella di prova di Android.
val chiavi = rootProject.file("../chiavi")
val firma = Properties().apply {
    File(chiavi, "auto-obd-keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "org.prandoni.bot"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.prandoni.bot"
        minSdk = 28          // Note 8: Android 9
        targetSdk = 28       // l'app non passa dal Play Store
        versionCode = 33
        versionName = "1.22.2"
        buildConfigField("String", "CASA", "\"$casaUrl\"")
        buildConfigField("String", "MEMORIA", "\"$memoriaUrl\"")
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }   // x86_64 per l'emulatore
    }
    signingConfigs {
        create("casa") {
            firma.getProperty("storeFile")?.let { storeFile = File(chiavi, it) }
            storePassword = firma.getProperty("storePassword")
            keyAlias = firma.getProperty("keyAlias")
            keyPassword = firma.getProperty("keyPassword")
        }
    }
    // stessa firma anche per la debug: si passa dall'una all'altra senza disinstallare
    buildTypes { all { signingConfig = signingConfigs.getByName(if (firma.isEmpty) "debug" else "casa") } }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // OpenCV serve solo sul telefono vero: nell'emulatore sono 55 MB, e senza il bot semplicemente non riconosce nessuno
    packaging { jniLibs { excludes += "lib/x86_64/libopencv_java4.so" } }
    lint { checkReleaseBuilds = false }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("org.opencv:opencv:4.10.0")      // solo per riconoscere i volti, tutto nel telefono
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
