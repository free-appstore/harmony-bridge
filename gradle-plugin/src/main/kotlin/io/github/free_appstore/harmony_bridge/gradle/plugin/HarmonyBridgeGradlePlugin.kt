@file:Suppress("unused")

package io.github.free_appstore.harmony_bridge.gradle.plugin

import io.github.free_appstore.harmony_bridge.gradle.plugin.tasks.registerPublishDebugBinariesToHarmonyAppTask
import io.github.free_appstore.harmony_bridge.gradle.plugin.tasks.registerPublishReleaseBinariesToHarmonyAppTask
import io.github.free_appstore.harmony_bridge.gradle.plugin.util.ProjectWrapper
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.kotlin.dsl.create

internal class HarmonyBridgeGradlePlugin : Plugin<Project> {

    private companion object {
        val OHOS_TARGETS = listOf("ohosArm64", "ohosX64")
    }

    override fun apply(target: Project) {
        val ext = target.extensions.create<HarmonyBridgeExtension>("harmonyBridge")

        target.afterEvaluate {
            val harmonyAppProjectPath = ext.harmonyAppProjectPath.orNull?.let(this::file)
            if (harmonyAppProjectPath != null) {
                if (!harmonyAppProjectPath.exists()) {
                    throw HarmonyBridgeException("harmonyBridge: harmonyAppProjectPath is not exists")
                }
                ProjectWrapper(this).apply {
                    registerPublishDebugBinariesToHarmonyAppTask(harmonyAppProjectPath)
                    registerPublishReleaseBinariesToHarmonyAppTask(harmonyAppProjectPath)
                }
            }
        }
        target.configurations.configureEach {
            val versionMappings = ext.ohosVersionMappings.getVersionMappings()
            if (isOhosTargetConfiguration(name)) {
                if (isCanBeResolved) {
                    resolutionStrategy.eachDependency {
                        val mappedVersion = versionMappings["${requested.group}:${requested.name}"]
                            ?: return@eachDependency
                        useVersion(mappedVersion)
                    }
                }
                if (versionMappings.isNotEmpty()) {
                    this.dependencies.forEach {
                        if (it !is ExternalModuleDependency) return@forEach
                        val mappedVersion = versionMappings["${it.group}:${it.name}"] ?: return@forEach
                        if (it.version == mappedVersion) return@forEach
                        val replacement = it.copy().apply {
                            version { require(mappedVersion) }
                        }
                        this.dependencies -= it
                        this.dependencies += replacement
                    }
                }
            }
            if (isMetadataConfiguration(name) && isCanBeResolved) {
                resolutionStrategy.eachDependency {
                    val mappedVersion = versionMappings["${requested.group}:${requested.name}"]
                    if (mappedVersion != null) {
                        useVersion(mappedVersion)
                        return@eachDependency
                    }
                    val requestedVersion = requested.version ?: return@eachDependency
                    if (requestedVersion in versionMappings.values) {
                        useVersion(requestedVersion)
                    }
                }
            }
        }
    }

    private fun isOhosTargetConfiguration(configurationName: String): Boolean =
        OHOS_TARGETS.any { configurationName.startsWith(it) }

    private fun isMetadataConfiguration(configurationName: String): Boolean =
        configurationName.contains("metadata", ignoreCase = true)
}
