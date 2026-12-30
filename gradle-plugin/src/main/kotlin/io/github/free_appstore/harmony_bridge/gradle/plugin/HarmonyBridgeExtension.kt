package io.github.free_appstore.harmony_bridge.gradle.plugin

import org.gradle.api.Action
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.internal.catalog.ExternalModuleDependencyFactory
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.newInstance
import javax.inject.Inject

abstract class HarmonyBridgeExtension @Inject constructor(
    objects: ObjectFactory
) {

    val ohosVersionMappings = objects.newInstance<OhosVersionMappings>()

    fun ohosVersionMappings(action: Action<OhosVersionMappings>) {
        action.execute(ohosVersionMappings)
    }
}

abstract class OhosVersionMappings @Inject constructor() {

    internal val dependencyNotations = mutableListOf<DependencyNotation>()

    fun mapping(dependencyNotation: Any, version: Any) {
        val dependencyNotation = parseDependencyNotation(dependencyNotation)
        val version = parseVersion(version)
        dependencyNotations += dependencyNotation.copy(version = version)
    }

    private fun parseDependencyNotation(dependencyNotation: Any): DependencyNotation = when (dependencyNotation) {
        is String -> {
            val group = dependencyNotation.split(":")
            if (group.size != 2 || group.first().isBlank() || group.last().isBlank()) {
                throw HarmonyBridgeException("harmonyBridge: module must be in 'group:name' format, was '$dependencyNotation'")
            }
            DependencyNotation(
                name = group.first(),
                group = group.last(),
                version = ""
            )
        }

        is Provider<*> -> {
            when (val dependencyNotation = dependencyNotation.get()) {
                is MinimalExternalModuleDependency -> {
                    DependencyNotation(
                        name = dependencyNotation.name,
                        group = dependencyNotation.group,
                        version = ""
                    )
                }

                else -> throw HarmonyBridgeException("harmonyBridge: dependencyNotation must be a MinimalExternalModuleDependency, was '$dependencyNotation'")
            }
        }

        is ExternalModuleDependencyFactory.DependencyNotationSupplier -> {
            val dependencyNotation = dependencyNotation.asProvider().get()

            DependencyNotation(
                name = dependencyNotation.name,
                group = dependencyNotation.group,
                version = ""
            )
        }

        else -> throw HarmonyBridgeException("harmonyBridge: dependencyNotation must be a String, Provider<MinimalExternalModuleDependency> or ExternalModuleDependencyFactory.DependencyNotationSupplier, was '$dependencyNotation'")
    }

    private fun parseVersion(version: Any): String = when (version) {
        is String -> version
        is Provider<*> -> {
            when (val version = version.get()) {
                is String -> version
                else -> throw HarmonyBridgeException("harmonyBridge: version must be a String, Provider<String> or ExternalModuleDependencyFactory.VersionNotationSupplier, was '$version'")
            }
        }

        is ExternalModuleDependencyFactory.VersionNotationSupplier -> version.asProvider().get()
        else -> throw HarmonyBridgeException("harmonyBridge: version must be a String, Provider<String> or ExternalModuleDependencyFactory.VersionNotationSupplier, was '$version'")
    }
}

internal data class DependencyNotation(
    val group: String,
    val name: String,
    val version: String
)