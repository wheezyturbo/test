import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.android.application") version "8.7.3" apply false
    id("com.android.library") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}

val build = System.getenv("GITHUB_RUN_NUMBER") ?: "1"

subprojects {
    plugins.withId("com.android.application") {
        extensions.configure<ApplicationExtension> {
            namespace = "com.wheezyturbo.${project.name}"
            compileSdk = 35
            defaultConfig {
                applicationId = "com.wheezyturbo.${project.name}"
                minSdk = 26
                targetSdk = 35
                versionCode = build.toInt()
                versionName = "1.0.$build"
            }
            // Prototype-only key, committed on purpose so every build installs over the last one.
            signingConfigs {
                create("lab") {
                    storeFile = rootProject.file("lab.keystore")
                    storePassword = "android"
                    keyAlias = "lab"
                    keyPassword = "android"
                }
            }
            buildTypes {
                getByName("release") {
                    isMinifyEnabled = true
                    isShrinkResources = true
                    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
                    signingConfig = signingConfigs.getByName("lab")
                }
            }
            buildFeatures { compose = true }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
        }
        dependencies {
            add("implementation", project(":kit"))
            add("testImplementation", "junit:junit:4.13.2")
            add("testImplementation", "org.json:json:20240303")
        }
    }
    plugins.withId("com.android.library") {
        extensions.configure<LibraryExtension> {
            namespace = "com.wheezyturbo.${project.name}"
            compileSdk = 35
            defaultConfig { minSdk = 26 }
            buildFeatures { compose = true }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
        }
    }
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            optIn.addAll(
                "androidx.compose.material3.ExperimentalMaterial3Api",
                "androidx.compose.foundation.ExperimentalFoundationApi",
                "androidx.compose.foundation.layout.ExperimentalLayoutApi",
                "androidx.compose.ui.text.ExperimentalTextApi",
            )
        }
    }
}
