@file:Suppress("unused")

package io.github.free_appstore.harmony_bridge.gradle.plugin

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

internal class HarmonyBridgeGradlePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val ext = target.extensions.create<HarmonyBridgeExtension>("harmonyBridge")
        target.afterEvaluate {
            val dependencyNotations = ext.ohosVersionMappings.dependencyNotations
        }
    }
}