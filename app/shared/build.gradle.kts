import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    id("io.github.free-appstore.harmony-bridge")
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    jvm()
    js {
        browser()
        binaries.executable()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }
    listOf(
        ohosArm64(),
        ohosX64()
    ).forEach { ohosTarget ->
        ohosTarget.binaries.sharedLib {
            baseName = "kn"
            optimized = buildType == NativeBuildType.RELEASE
            debuggable = buildType == NativeBuildType.DEBUG
            export(libs.compose.export)
        }
        ohosTarget.compilations.getByName("main") {
            cinterops.create("resource") {
                defFile(file("src/ohosMain/cinterop/resource.def"))
                includeDirs(file("src/ohosMain/cinterop/include"))
            }
        }
    }
    android {
        namespace = "io.github.free_appstore.harmony_bridge.app.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
        }
        commonMain.dependencies {
            api(project(":core"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jsMain.dependencies {
            implementation(libs.wrappers.browser)
        }
        ohosMain.dependencies {
            api(libs.compose.export)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}

harmonyBridge {
    harmonyAppProjectPath = "../harmonyApp"

    ohosVersionMappings {
        mapping(libs.compose.runtime, libs.versions.composeMultiplatform.ohos)
        mapping(libs.compose.foundation, libs.versions.composeMultiplatform.ohos)
        mapping(libs.compose.material3, libs.versions.material3.ohos)
        mapping(libs.compose.ui, libs.versions.composeMultiplatform.ohos)
        mapping(libs.compose.components.resources, libs.versions.composeMultiplatform.ohos)
        mapping(libs.compose.uiToolingPreview, libs.versions.composeMultiplatform.ohos)
        mapping(libs.compose.export, libs.versions.composeMultiplatform.ohos)
        mapping(libs.androidx.lifecycle.viewmodel, libs.versions.androidx.lifecycle.ohos)
        mapping(libs.androidx.lifecycle.viewmodel.compose, libs.versions.androidx.lifecycle.ohos)
        mapping(libs.androidx.lifecycle.runtimeCompose, libs.versions.androidx.lifecycle.ohos)
    }
}
compose.resources {
    generateResClass = always
}