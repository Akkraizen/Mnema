import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

class ArchitectureCheckPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val modules = provider {
            subprojects.filter { it.buildFile.exists() }.map { it.path }.sorted()
        }
        val dependencies = provider {
            subprojects.flatMap { module ->
                module.configurations
                    .filter { isProductionConfiguration(it.name) }
                    .flatMap { configuration ->
                        configuration.dependencies.withType(ProjectDependency::class.java)
                            .map { ModuleDependency(module.path, it.path).encode() }
                    }
            }.distinct().sorted()
        }
        tasks.register("checkArchitecture", ArchitectureCheckTask::class.java) {
            group = "verification"
            description = "Fails when a module depends on a layer it must not see."
            this.modules.set(modules)
            this.dependencies.set(dependencies)
        }
        Unit
    }

    private fun isProductionConfiguration(name: String): Boolean {
        if (name.contains("test", ignoreCase = true)) return false
        return name in PLAIN_CONFIGURATIONS || PRODUCTION_SOURCE_SET_SUFFIXES.any(name::endsWith)
    }

    private companion object {
        val PLAIN_CONFIGURATIONS = setOf("api", "implementation", "compileOnly", "runtimeOnly")
        val PRODUCTION_SOURCE_SET_SUFFIXES = listOf("MainApi", "MainImplementation", "MainCompileOnly", "MainRuntimeOnly")
    }
}
