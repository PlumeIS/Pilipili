plugins { id("com.android.library") }
android {
    namespace = "cn.plumc.fkbilibili.comments"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(project(":core"))
    implementation(project(":filter-engine"))
    compileOnly("io.github.libxposed:api:102.0.0")
}
