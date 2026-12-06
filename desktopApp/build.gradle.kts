import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(projects.shared)
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "io.github.jerrycode777.structlens.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "StructLens"
            packageVersion = "1.0.0"
            // The packaged runtime carries only these modules: what suggestRuntimeModules lists, plus TLS and
            // name lookups for the AI's HTTPS calls.
            modules(
                "java.instrument",
                "java.management",
                "java.naming",
                "jdk.crypto.ec",
                "jdk.security.auth",
                "jdk.unsupported",
            )

            // Installer and app icons: the StructLens mark, rendered from createAppIcon() in AppIcon.kt.
            macOS {
                iconFile.set(project.file("packaging/icon.icns"))
            }
            windows {
                iconFile.set(project.file("packaging/icon.ico"))
            }
            linux {
                iconFile.set(project.file("packaging/icon.png"))
            }
        }
    }
}
