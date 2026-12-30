package io.github.free_appstore.harmony_bridge.gradle.plugin.util

import org.gradle.api.Project

@JvmInline
internal value class ProjectWrapper(
    private val target: Project
) {

    fun <R> configure(block: Project.() -> R): R {
        return target.block()
    }
}