package io.github.free_appstore.harmony_bridge.gradle.plugin

import org.gradle.api.Action
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.internal.catalog.ExternalModuleDependencyFactory
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.HasConfigurableValue
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.property
import javax.inject.Inject

abstract class HarmonyBridgeExtension @Inject constructor(
    objects: ObjectFactory
) {

    val harmonyAppProjectPath = objects.property<String>().convention(null).apply(HasConfigurableValue::finalizeValueOnRead)

    val ohosVersionMappings = objects.newInstance<OhosVersionMappings>()

    fun ohosVersionMappings(action: Action<OhosVersionMappings>) {
        action.execute(ohosVersionMappings)
    }
}

abstract class OhosVersionMappings @Inject constructor() {

    private val versionMappings = mutableMapOf<String, String>()

    internal fun getVersionMappings(): Map<String, String> = versionMappings

    fun mapping(dependencyNotation: Any, version: Any) {
        val notation = parseDependencyNotation(dependencyNotation)
        versionMappings[notation] = parseVersion(version)
    }

    private fun parseDependencyNotation(dependencyNotation: Any): String = when (dependencyNotation) {
        is String -> {
            val parts = dependencyNotation.split(":")
            if (parts.size != 2 || parts.first().isBlank() || parts.last().isBlank()) {
                throw HarmonyBridgeException("harmonyBridge: module must be in 'group:name' format, was '$dependencyNotation'")
            }
            dependencyNotation
        }

        is Provider<*> -> {
            when (val dependencyNotation = dependencyNotation.get()) {
                is MinimalExternalModuleDependency -> dependencyNotation.toDependencyNotation()

                else -> throw HarmonyBridgeException("harmonyBridge: dependencyNotation must be a MinimalExternalModuleDependency, was '$dependencyNotation'")
            }
        }

        is ExternalModuleDependencyFactory.DependencyNotationSupplier -> {
            dependencyNotation.asProvider().get().toDependencyNotation()
        }

        else -> throw HarmonyBridgeException("harmonyBridge: dependencyNotation must be a String, Provider<MinimalExternalModuleDependency> or ExternalModuleDependencyFactory.DependencyNotationSupplier, was '$dependencyNotation'")
    }

    private fun MinimalExternalModuleDependency.toDependencyNotation() = "$group:$name"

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