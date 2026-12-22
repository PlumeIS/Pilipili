plugins { id("com.android.application") }
android {
    namespace = "cn.plumc.fkbilibili"
    compileSdk = 37
    defaultConfig {
        applicationId = "cn.plumc.fkbilibili"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.2.1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { buildConfig = true }
    buildTypes { release { isMinifyEnabled = false } }
    packaging { resources.merges += "META-INF/xposed/*" }
}
dependencies {
    implementation("com.google.android.material:material:1.13.0")
    implementation(project(":core"))
    implementation(project(":feature-fixes"))
    implementation(project(":feature-comments"))
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
}
