import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "hu.steintyqsou.grannylauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "hu.steintyqsou.grannylauncher"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        viewBinding = true
    }

    // Kiadasi alairas: a kulcs es a jelszava a taroloN KIVUL van. A `keystore.properties`
    // (gitignore-ban) adja meg: storeFile, storePassword, keyAlias, keyPassword.
    // Ha nincs meg, a release build alairatlan marad.
    val signingProps = Properties().apply {
        val f = rootProject.file("keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    signingConfigs {
        if (signingProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Nincs kodzsugoritas: a kiadas pontosan az a kod, amit a tesztek es a
            // telefonos probak lefedtek (R8 nelkul nincs reflexios meglepetes).
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true

            /*
             * A forrast olvaso tesztek (bekotes-ellenorzok, layout-ellenorzo) olyan
             * fajlokat neznek, amik a Gradle szamara NEM bemenetei a teszt-tasknak:
             * a `src/main/java` es a `res/` tartalma. Enelkul egy csak-XML valtozas
             * utan a task UP-TO-DATE marad, es a TEGNAPI zold szamokat adja vissza -
             * pontosan az a hazugsag, ami ellen az onteszt van. Egyszer meg is
             * tortent: egy szandekosan elrontott layout mellett is 292/292 jott.
             */
            all {
                it.inputs.dir("src/main/java").withPathSensitivity(
                    org.gradle.api.tasks.PathSensitivity.RELATIVE
                )
                it.inputs.dir("src/main/res").withPathSensitivity(
                    org.gradle.api.tasks.PathSensitivity.RELATIVE
                )
            }
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // A kep valodi tajolasa (EXIF): a fektetve keszult foto is egyenesen alljon.
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // QR-kod a bemutatoban: a link a gondozo sajat telefonjaval olvashato be.
    implementation("com.google.zxing:core:3.5.3")

    // Sajat kamera: a rendszer kamera-appja egy masik csomag, amit a kioszk nem enged elo.
    val camerax = "1.3.4"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-video:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    testImplementation("junit:junit:4.13.2")
    // Az Android `org.json`-ja unit tesztben csak csonk (az `isReturnDefaultValues`
    // miatt NEM dobna, hanem csendben nullat adna) - a valodi konyvtar kell, hogy a
    // radio-csomagok elemzeset tenyleg merjuk.
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
}
