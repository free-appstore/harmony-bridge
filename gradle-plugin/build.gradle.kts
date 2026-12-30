plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
    alias(libs.plugins.maven.publish)
}

val harmonyBridgeVersion = property("harmonyBridge.version").toString()
val harmonyBridgeAutomaticRelease = property("harmonyBridge.automaticRelease").toString().toBoolean()

group = "io.github.free_appstore.harmony_bridge.gradle.plugin"
version = harmonyBridgeVersion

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

mavenPublishing {
    publishToMavenCentral(automaticRelease = harmonyBridgeAutomaticRelease)
    signAllPublications()

    coordinates("io.github.free-appstore", "harmony-bridge-gradle-plugin", harmonyBridgeVersion)

    pom {
        name.set("Harmony Bridge Gradle Plugin")
        description.set("Harmony Bridge Gradle Plugin")
        inceptionYear.set("2026")
        url.set("https://github.com/free-appstore/harmony-bridge")
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("free-appstore")
                name.set("free-appstore")
                url.set("https://github.com/free-appstore")
            }
        }

        scm {
            url.set("https://github.com/free-appstore/harmony-bridge")
            connection.set("scm:git:git://github.com/free-appstore/harmony-bridge.git")
            developerConnection.set("scm:git:ssh://git@github.com:free-appstore/harmony-bridge.git")
        }
    }
}