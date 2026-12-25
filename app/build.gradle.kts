import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "be.motrainer.app"
    // Compose 1.13 demande au moins la version 37.1 des API Android pour compiler.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "be.motrainer.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    androidResources {
        // Langues de l'interface. L'anglais et l'arabe s'ajoutent ici quand leur contenu est prêt.
        localeFilters += listOf("nl", "fr")
    }

    signingConfigs {
        // Clé de test versionnée : chaque APK de test peut se réinstaller par-dessus le précédent.
        // Elle ne sert jamais à la version publiée (Play App Signing).
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-test"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.maxHeapSize = "1536m"
                // Le détail d'un test en échec s'affiche dans le journal du CI, sans ouvrir le rapport.
                test.testLogging {
                    events("failed")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                }
                // Images des écrans (ScreenCapturesTest), seulement à la demande : -Pcaptures
                test.systemProperty("motrainer.captures", providers.gradleProperty("captures").isPresent.toString())
                test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            }
        }
    }

    lint {
        textReport = true
        explainIssues = false
    }
}

extensions.configure<KotlinAndroidProjectExtension> {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Copie les bibliothèques de compilation dans app/build/classpath-export.
// Sert à contrôler le code Kotlin sur une machine sans accès aux dépôts Maven.
tasks.register("exportClasspath") {
    val artifactType = Attribute.of("artifactType", String::class.java)
    val jars = listOf("debugCompileClasspath", "debugUnitTestCompileClasspath").map { name ->
        configurations.getByName(name).incoming.artifactView {
            attributes { attribute(artifactType, "android-classes-jar") }
            // Uniquement les bibliothèques externes : la tâche ne doit pas dépendre de la compilation de l'app.
            componentFilter { it is ModuleComponentIdentifier }
            lenient(true)
        }.files
    }
    val target = layout.buildDirectory.dir("classpath-export")
    inputs.files(jars)
    outputs.dir(target)
    doLast {
        val dir = target.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        jars.flatMap { it.files }.distinct().forEachIndexed { index, file ->
            file.copyTo(dir.resolve("%03d-%s".format(index, file.name)))
        }
    }
}
