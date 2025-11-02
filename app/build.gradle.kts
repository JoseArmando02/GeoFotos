plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.geofotos"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.geofotos"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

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

    // Para el visor de imagenes (RecyclerView)
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    //Para cargar las imagenes (Glide)
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")

    // Para el Floating Action Button (FAB)
    implementation("com.google.android.material:material:1.12.0")

    // Para los nuevos ActivityResultLaunchers (permisos, cámara)
    implementation("androidx.activity:activity-ktx:1.9.0")
    implementation("androidx.fragment:fragment-ktx:1.7.1")

    // Para el servicio de Ubicación (GPS)
    implementation("com.google.android.gms:play-services-location:21.2.0")

    // Para leer y escribir metadatos EXIF (la geolocalización)
    implementation("androidx.exifinterface:exifinterface:1.3.7")


}