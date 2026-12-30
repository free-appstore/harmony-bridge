plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.ktor) apply false
}

val composeVersion: String = libs.versions.composeMultiplatform.asProvider().get()
val ohosComposeVersion: String = libs.versions.composeMultiplatform.ohos.get()
val skikoJsWasmRuntime = "org.jetbrains.skiko:skiko-js-wasm-runtime:${libs.versions.skiko.get()}"

allprojects {
    configurations.configureEach {
        // The Compose 1.12.0-0.1.0 plugin fork resolves its Skiko version by introspecting
        // org.jetbrains.compose.ui:ui-graphics through a detached configuration, which fails
        // because the fork metadata does not publish the desktop variant. Declare the web
        // Skiko runtime explicitly so the failing default dependency provider is not used.
        if (name == "COMPOSE_SKIKO_JS_WASM_RUNTIME") {
            dependencies.add(project.dependencies.create(skikoJsWasmRuntime))
        }

        // Some Compose plugin fork internals (e.g. Compose Hot Reload's dev source set)
        // inject dependencies using the plugin's own fork version. Non-OHOS configurations
        // must keep using the upstream Compose artifacts, which are not published with the
        // fork suffix.
        if (isCanBeResolved && !name.contains("ohos", ignoreCase = true)) {
            resolutionStrategy.eachDependency {
                if (requested.group.startsWith("org.jetbrains.compose") &&
                    requested.version == ohosComposeVersion
                ) {
                    useVersion(composeVersion)
                }
            }
        }
    }
}
