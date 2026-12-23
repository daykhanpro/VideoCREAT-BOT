plugins {
    id("com.android.application") version "8.11.1"
    id("org.jetbrains.kotlin.android") version "2.2.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0"
}
// Android manifest hökman gerek: build wagtynda özi ýazylýar
val manifest = file("build/gen/AndroidManifest.xml").apply {
    parentFile.mkdirs()
    writeText("""<manifest xmlns:android="http://schemas.android.com/apk/res/android">
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC"/>
<uses-permission android:name="android.permission.WAKE_LOCK"/>
<application android:label="Akdepe Ai" android:theme="@android:style/Theme.Material.NoActionBar">
<activity android:name=".MainActivity" android:exported="true" android:windowSoftInputMode="adjustResize"
 android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|uiMode|keyboardHidden">
<intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
</activity>
<service android:name=".Work" android:exported="false" android:foregroundServiceType="dataSync"/>
<provider android:name=".Files" android:authorities="com.akdepe.ai.files" android:exported="false" android:grantUriPermissions="true"/>
</application></manifest>""")
}
android {
    namespace = "com.akdepe.ai"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.akdepe.ai"
        minSdk = 29; targetSdk = 36; versionCode = 6; versionName = "1.5"
        ndk { abiFilters += "arm64-v8a" }
    }
    // Hemişelik açar: GitHub Secrets-den gelýär
    val keyPath = System.getenv("KEYSTORE_FILE")
    if (keyPath != null) signingConfigs.create("release") {
        storeFile = file(keyPath)
        storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = "tekstwideo"
        keyPassword = System.getenv("KEYSTORE_PASSWORD")
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (keyPath != null) "release" else "debug")
        }
    }
    sourceSets.getByName("main") {
        this.manifest.srcFile("build/gen/AndroidManifest.xml")
        java.setSrcDirs(listOf("src")); kotlin.setSrcDirs(listOf("src"))
        resources.setSrcDirs(listOf("src"))
    }
    packaging { resources.excludes += "**/*.kt" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
}
