plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}

group = "io.github.free_appstore.harmony_bridge.gradle.plugin"
version = "1.0.0-alpha01"

repositories {
    mavenCentral()
    gradlePluginPortal()
}

gradlePlugin {
    plugins {
        create("harmonyBridge") {
            id = "io.github.free-appstore.harmony-bridge"
            implementationClass = "io.github.free_appstore.harmony_bridge.gradle.plugin.HarmonyBridgeGradlePlugin"
            displayName = "HarmonyBridgeGradlePlugin"
        }
    }
}
