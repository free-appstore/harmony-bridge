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

    val harmonyAppProjectPath = objects.property<String>()
        .convention(null)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val baseName = objects.property<String>()
        .convention(null)
        .apply(HasConfigurableValue::finalizeValueOnRead)

    val ohosVersionMappings = objects.newInstance<OhosVersionMappings>()

    fun ohosVersionMappings(action: Action<OhosVersionMappings>) {
        action.execute(ohosVersionMappings)
    }
}

abstract class OhosVersionMappings @Inject constructor() {

    internal val dependencyNotations = mutableListOf<DependencyNotation>()
    private var mappingsChangedListener: ((List<DependencyNotation>) -> Unit)? = null

    internal fun onMappingsChanged(listener: (List<DependencyNotation>) -> Unit) {
        mappingsChangedListener = listener
    }

    fun mapping(dependencyNotation: Any, version: Any) {
        val notation = parseDependencyNotation(dependencyNotation)
        val parsedVersion = parseVersion(version)
        dependencyNotations += notation.copy(version = parsedVersion)
        mappingsChangedListener?.invoke(dependencyNotations)
    }

    private fun parseDependencyNotation(dependencyNotation: Any): DependencyNotation = when (dependencyNotation) {
        is String -> {
            val parts = dependencyNotation.split(":")
            if (parts.size != 2 || parts.first().isBlank() || parts.last().isBlank()) {
                throw HarmonyBridgeException("harmonyBridge: module must be in 'group:name' format, was '$dependencyNotation'")
            }
            DependencyNotation(
                group = parts.first(),
                name = parts.last(),
                version = ""
            )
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

    private fun MinimalExternalModuleDependency.toDependencyNotation() =
        DependencyNotation(
            group = group,
            name = name,
            version = ""
        )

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