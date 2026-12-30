@file:Suppress("unused")

package io.github.free_appstore.harmony_bridge.gradle.plugin

import io.github.free_appstore.harmony_bridge.gradle.plugin.tasks.registerPublishDebugBinariesToHarmonyAppTask
import io.github.free_appstore.harmony_bridge.gradle.plugin.tasks.registerPublishReleaseBinariesToHarmonyAppTask
import io.github.free_appstore.harmony_bridge.gradle.plugin.util.ProjectWrapper
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.kotlin.dsl.create

internal class HarmonyBridgeGradlePlugin : Plugin<Project> {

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

        val versionMappings = mutableMapOf<String, String>()
        val mappedVersions = mutableSetOf<String>()

        fun applyMappings(configuration: Configuration) {
            if (!isOhosTargetConfiguration(configuration.name)) return
            rewriteDependencies(configuration, ext.ohosVersionMappings.dependencyNotations)
        }

        target.configurations.configureEach {
            if (isOhosTargetConfiguration(name)) {
                if (isCanBeResolved) {
                    resolutionStrategy.eachDependency {
                        val version = versionMappings["${requested.group}:${requested.name}"]
                            ?: return@eachDependency
                        useVersion(version)
                    }
                }
                applyMappings(this)
            }

            if (isMetadataConfiguration(name) && isCanBeResolved) {
                resolutionStrategy.eachDependency {
                    val mapped = versionMappings["${requested.group}:${requested.name}"]
                    if (mapped != null) {
                        useVersion(mapped)
                        return@eachDependency
                    }
                    val requestedVersion = requested.version ?: return@eachDependency
                    if (requestedVersion in mappedVersions) {
                        useVersion(requestedVersion)
                    }
                }
            }
        }

        ext.ohosVersionMappings.onMappingsChanged { mappings ->
            mappings.forEach {
                versionMappings["${it.group}:${it.name}"] = it.version
                mappedVersions += it.version
            }
            target.configurations.forEach { applyMappings(it) }
        }
    }

    private fun rewriteDependencies(
        configuration: Configuration,
        mappings: List<DependencyNotation>
    ) {
        if (mappings.isEmpty()) return

        val versionsByModule = mappings.associate { "${it.group}:${it.name}" to it.version }
        val dependenciesToRewrite = configuration.dependencies
            .filterIsInstance<ExternalModuleDependency>()
            .mapNotNull { dependency ->
                val mappedVersion = versionsByModule["${dependency.group}:${dependency.name}"]
                    ?: return@mapNotNull null
                if (dependency.version == mappedVersion) return@mapNotNull null
                dependency to mappedVersion
            }

        dependenciesToRewrite.forEach { (dependency, mappedVersion) ->
            val replacement = dependency.copy().apply {
                version { require(mappedVersion) }
            }
            configuration.dependencies.remove(dependency)
            configuration.dependencies.add(replacement)
        }
    }

    private fun isOhosTargetConfiguration(configurationName: String): Boolean =
        OHOS_TARGETS.any { configurationName.startsWith(it) }

    private fun isMetadataConfiguration(configurationName: String): Boolean =
        configurationName.contains("metadata", ignoreCase = true)

    private companion object {
        val OHOS_TARGETS = listOf("ohosArm64", "ohosX64")
    }
}
