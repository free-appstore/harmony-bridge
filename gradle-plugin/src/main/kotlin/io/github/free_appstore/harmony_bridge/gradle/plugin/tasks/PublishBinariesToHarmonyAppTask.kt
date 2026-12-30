package io.github.free_appstore.harmony_bridge.gradle.plugin.tasks

import io.github.free_appstore.harmony_bridge.gradle.plugin.HarmonyBridgeException
import io.github.free_appstore.harmony_bridge.gradle.plugin.util.asUnderscoredIdentifier
import io.github.free_appstore.harmony_bridge.gradle.plugin.util.capitalizeUS
import io.github.free_appstore.harmony_bridge.gradle.plugin.util.PluginIds
import io.github.free_appstore.harmony_bridge.gradle.plugin.util.ProjectWrapper
import org.gradle.api.DefaultTask
import org.gradle.api.NamedDomainObjectCollection
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import java.io.File
import javax.inject.Inject

internal fun ProjectWrapper.registerPublishDebugBinariesToHarmonyAppTask(harmonyAppProjectPath: File) {
    registerPublishBinariesToHarmonyAppTask(harmonyAppProjectPath, buildType = "debug")
}

internal fun ProjectWrapper.registerPublishReleaseBinariesToHarmonyAppTask(harmonyAppProjectPath: File) {
    registerPublishBinariesToHarmonyAppTask(harmonyAppProjectPath, buildType = "release")
}

private fun ProjectWrapper.registerPublishBinariesToHarmonyAppTask(
    harmonyAppProjectPath: File,
    buildType: String,
) = configure {
    val capBuildType = buildType.capitalizeUS()
    val ohosTargetNames = ohosTargetNames()
    if (ohosTargetNames.isEmpty()) return@configure
    val sharedLibraryBaseNameByTarget = sharedLibraryBaseNameByTarget(buildType)
    val resourceGenerationTasks = this.tasks.matching { task ->
        task.name.startsWith("generateResourceAccessorsFor") ||
            task.name.startsWith("generateActualResourceCollectorsFor") ||
            task.name.startsWith("generateExpectResourceCollectorsFor") ||
            task.name.startsWith("generateComposeResClass") ||
            task.name == "generateOhosRendererBackendEntryPoint"
    }
    this.tasks.matching { it.name.startsWith("compileKotlinOhos") }.configureEach {
        dependsOn(resourceGenerationTasks)
    }

    val linkTasks = ohosTargetNames.map { "link${capBuildType}Shared${it.capitalizeUS()}" }

    val abiByTarget = ohosTargetNames.associateWith { targetName ->
        when (targetName) {
            "ohosArm64" -> "arm64-v8a"
            "ohosX64" -> "x86_64"
            else -> throw HarmonyBridgeException("Unknown target name: $targetName")
        }
    }

    val composeResourcePackagesProvider = this.provider {
        val localProjectDirs = this.collectTransitiveLocalProjectDirs()
        this.collectComposeResourcePackageMap(localProjectDirs)
    }

    this.tasks.register<PublishBinariesToHarmonyAppTask>("publish${capBuildType}BinariesToHarmonyApp") {
        group = "harmonyBridge"

        dependsOn(
            "prepareComposeResourcesTaskForCommonMain",
            "generateResourceAccessorsForCommonMain",
            "generateResourceAccessorsForNativeMain",
            "generateComposeResClass",
            "generateExpectResourceCollectorsForCommonMain",
            "generateOhosRendererBackendEntryPoint"
        )
        dependsOn(tasks.matching {
            it.name.startsWith("generateResourceAccessorsForOhos") ||
                it.name.startsWith("generateActualResourceCollectorsForOhos")
        })
        dependsOn(linkTasks)

        this.projectDirectory.set(project.layout.projectDirectory)
        this.harmonyAppProjectPath.set(harmonyAppProjectPath)
        this.buildType.set(buildType)
        this.composeResourcePackages.set(composeResourcePackagesProvider)
        this.abiByTarget.set(abiByTarget)
        this.libraryBaseNameByTarget.set(sharedLibraryBaseNameByTarget)
    }
}

private abstract class PublishBinariesToHarmonyAppTask : DefaultTask() {

    @get:InputDirectory
    abstract val projectDirectory: DirectoryProperty

    @get:Input
    abstract val composeResourcePackages: MapProperty<File, String>

    @get:Input
    abstract val harmonyAppProjectPath: Property<File>

    @get:Input
    abstract val buildType: Property<String>

    @get:Input
    abstract val abiByTarget: MapProperty<String, String>

    @get:Input
    abstract val libraryBaseNameByTarget: MapProperty<String, String>

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun run() {
        val harmonyAppDir = this.harmonyAppProjectPath.get()
        val buildType = this.buildType.get()
        val abiByTarget = this.abiByTarget.get()
        val libraryBaseNameByTarget = this.libraryBaseNameByTarget.get()
        val projectDirectory = this.projectDirectory.get()

        // clear previously published files, including artifacts from older baseName values
        abiByTarget.forEach { (targetName, abi) ->
            val baseName = libraryBaseNameByTarget.getValue(targetName)
            val includeDir = harmonyAppDir.resolve("entry/src/main/cpp/include/$abi")
            val libsDir = harmonyAppDir.resolve("entry/libs/$abi")
            includeDir.listFiles()
                ?.filter { it.isFile && it.name.startsWith("lib") && it.name.endsWith("_api.h") }
                ?.forEach { header ->
                    val previousBaseName = header.name.removePrefix("lib").removeSuffix("_api.h")
                    header.delete()
                    libsDir.resolve("lib$previousBaseName.so").delete()
                }
            includeDir.resolve("lib${baseName}_api.h").delete()
            libsDir.resolve("lib$baseName.so").delete()
        }
        fs.delete {
            delete(harmonyAppDir.resolve("entry/src/main/resources/rawfile/composeResources"))
        }

        abiByTarget.forEach { (targetName, abi) ->
            val baseName = libraryBaseNameByTarget.getValue(targetName)
            val binDir = projectDirectory.asFile.resolve("build/bin/$targetName/${buildType}Shared")
            deleteStaleSharedLibraryFiles(binDir, baseName)

            fs.copy {
                from(binDir.resolve("lib${baseName}_api.h"))
                into(harmonyAppDir.resolve("entry/src/main/cpp/include/$abi"))
            }
            fs.copy {
                from(binDir.resolve("lib$baseName.so"))
                into(harmonyAppDir.resolve("entry/libs/$abi"))
            }
        }
        this.composeResourcePackages.get().forEach { (moduleDir, composeResourcePackage) ->
            val src = moduleDir.resolve("src/commonMain/composeResources")
            if (!src.exists()) return@forEach
            fs.copy {
                from(src)
                into(harmonyAppDir.resolve("entry/src/main/resources/rawfile/composeResources/$composeResourcePackage"))
            }
        }
    }
}

/**
 * 获取依赖的全部本地模块路径
 */
private fun Project.collectTransitiveLocalProjectDirs(): List<File> {
    return configurations
        .asSequence()
        .filter { it.isCanBeResolved && it.name.endsWith("CompileKlibraries") }
        .flatMap { it.incoming.resolutionResult.allComponents }
        .mapNotNull { it.id as? ProjectComponentIdentifier }
        .mapNotNull { rootProject.findProject(it.projectPath)?.projectDir }
        .distinct()
        .toList()
}

/**
 * 获取依赖的全部本地模块的 compose.resources.packageOfResClass
 */
private fun Project.collectComposeResourcePackageMap(
    localProjectDirs: List<File>
): Map<File, String> = buildMap {
    localProjectDirs.forEach { dir ->
        val project = rootProject.allprojects.find { it.projectDir == dir }
            ?: return@forEach
        if (!project.plugins.hasPlugin(PluginIds.COMPOSE)) return@forEach
        val compose = project.extensions.findByName("compose") ?: return@forEach
        val resources = (compose as? ExtensionAware)?.extensions?.findByName("resources")
            ?: return@forEach
        this@buildMap[dir] = resources.getResourcePackage(project)
    }
}

private fun Project.sharedLibraryBaseNameByTarget(buildType: String): Map<String, String> {
    if (!plugins.hasPlugin(PluginIds.KOTLIN_MULTIPLATFORM)) return emptyMap()
    val kotlinExtension = extensions.findByName("kotlin") ?: return emptyMap()
    val targets = kotlinExtension.readPropertyValue("targets") as? NamedDomainObjectCollection<*>
        ?: return emptyMap()
    return targets.names.filter { "ohos" in it }.associateWith { targetName ->
        val target = targets.findByName(targetName)
            ?: throw HarmonyBridgeException("harmonyBridge: target '$targetName' not found")
        val binaries = target.readPropertyValue("binaries") as? Iterable<*>
            ?: throw HarmonyBridgeException("harmonyBridge: target '$targetName' has no binaries")
        val sharedLibrary = binaries.filterNotNull().firstOrNull { binary ->
            binary.readPropertyValue("name") == "${buildType}Shared" &&
                binary.readPropertyValue("outputKind")?.toString().equals("DYNAMIC", ignoreCase = true)
        } ?: binaries.filterNotNull().firstOrNull { binary ->
            val binaryBuildType = binary.readPropertyValue("buildType")?.toString()
            val outputKind = binary.readPropertyValue("outputKind")?.toString()
            binaryBuildType.equals(buildType, ignoreCase = true) &&
                outputKind.equals("DYNAMIC", ignoreCase = true)
        } ?: throw HarmonyBridgeException(
            "harmonyBridge: target '$targetName' has no $buildType shared library binary"
        )
        sharedLibrary.readPropertyValue("baseName") as? String
            ?: throw HarmonyBridgeException(
                "harmonyBridge: target '$targetName' shared library has no baseName"
            )
    }
}

private fun deleteStaleSharedLibraryFiles(directory: File, baseName: String) {
    val expectedFiles = setOf("lib$baseName.so", "lib${baseName}_api.h", "libcrt.so")
    directory.listFiles()?.forEach { file ->
        if (!file.isFile) return@forEach
        val isGenerated = file.name.endsWith(".so") || file.name.endsWith("_api.h")
        if (isGenerated && file.name !in expectedFiles) {
            file.delete()
        }
    }
}

private fun Project.ohosTargetNames(): List<String> {
    if (!plugins.hasPlugin(PluginIds.KOTLIN_MULTIPLATFORM)) return emptyList()
    val kotlinExtension = extensions.findByName("kotlin") ?: return emptyList()
    val targets = kotlinExtension.readPropertyValue("targets") ?: return emptyList()
    val targetNames = when (targets) {
        is NamedDomainObjectCollection<*> -> targets.names.toList()
        is Map<*, *> -> targets.keys.map { it.toString() }
        else -> (targets.readPropertyValue("names") as? Collection<*>)
            ?.map { it.toString() }
            .orEmpty()
    }
    return targetNames.filter { "ohos" in it }
}

/**
 * 通过反射读取扩展对象的公开 getter 属性，避免在编译期依赖其他 Gradle 插件。
 */
private fun Any.readPropertyValue(propertyName: String): Any? {
    val getterName = "get${propertyName.replaceFirstChar { it.uppercase() }}"
    val getter = javaClass.methods.firstOrNull {
        it.name == getterName && it.parameterCount == 0
    } ?: return null
    return getter.invoke(this)
}

/**
 * 参考来源
 *
 * [ResourcesDSL.kt](https://github.com/JetBrains/compose-multiplatform/blob/master/gradle-plugins/compose/src/main/kotlin/org/jetbrains/compose/resources/ResourcesDSL.kt)
 */
private fun Any.getResourcePackage(project: Project): String {
    val configuredPackage = (readPropertyValue("packageOfResClass") as? String).orEmpty()
    return configuredPackage.takeIf { it.isNotEmpty() } ?: run {
        val groupName = project.group.toString().lowercase().asUnderscoredIdentifier()
        val moduleName = project.name.lowercase().asUnderscoredIdentifier()
        val id = if (groupName.isNotEmpty()) "$groupName.$moduleName" else moduleName
        "$id.generated.resources"
    }
}
