plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvm("desktop")

    sourceSets {
        val desktopMain by getting {
            dependencies {
                implementation(libs.compose.ui)
                implementation(libs.compose.foundation)
                implementation(libs.compose.material3)
                implementation(libs.compose.material.icons.extended)
                implementation(libs.compose.components.resources)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

// sdk/ 의 OS별 platform-tools zip 을 풀어 Compose 앱 리소스 구조(<root>/<os>/platform-tools/...)로 준비한다.
// 패키징 시 현재 OS 폴더만 앱에 포함되며, 실행 시 System.getProperty("compose.application.resources.dir") 로 접근한다.
val adbResourcesDir = layout.buildDirectory.dir("adbResources")
val prepareAdbResources by tasks.registering(Sync::class) {
    listOf(
        "macos" to "platform-tools-mac.zip",
        "windows" to "platform-tools-win.zip",
    ).forEach { (os, zipName) ->
        from(zipTree(rootProject.file("sdk/$os/$zipName"))) {
            exclude("__MACOSX/**", "**/.DS_Store")
            // 최상위 폴더(platform-tools-mac / platform-tools-win)를 platform-tools 로 통일
            eachFile {
                relativePath = RelativePath(true, os, "platform-tools", *relativePath.segments.drop(1).toTypedArray())
            }
            includeEmptyDirs = false
        }
    }
    into(adbResourcesDir)
}

tasks.matching { it.name == "prepareAppResources" }.configureEach {
    dependsOn(prepareAdbResources)
}

// Compose 가 앱 이미지로 리소스를 복사할 때 실행 권한이 빠지므로 다시 부여한다. (macOS/Linux)
tasks.matching { it.name == "createDistributable" || it.name == "createReleaseDistributable" }.configureEach {
    doLast {
        outputs.files.asFileTree
            .matching { include("**/resources/platform-tools/**") }
            .forEach { it.setExecutable(true, false) }
    }
}

compose.desktop {
    application {
        mainClass = "MainKt"

        nativeDistributions {
            appResourcesRootDir.set(adbResourcesDir)

            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb
            )
            packageName = "MrSohnCapture"
            packageVersion = "1.0.15"

            windows {
                shortcut = true
                menu = true
                iconFile.set(project.file("src/desktopMain/resources/icon.ico"))
            }
            macOS {
                dockName = "MrSohnCapture"
                iconFile.set(project.file("src/desktopMain/resources/icon.icns"))
            }
            linux {
//                iconFile.set(project.file("desktopApp.png"))
            }
        }
    }
}
