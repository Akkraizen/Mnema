import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction

abstract class ArchitectureCheckTask : DefaultTask() {
    @get:Input
    abstract val modules: ListProperty<String>

    @get:Input
    abstract val dependencies: ListProperty<String>

    @TaskAction
    fun check() {
        val violations = findArchitectureViolations(modules.get(), dependencies.get().map(ModuleDependency::decode))
        if (violations.isNotEmpty()) {
            throw GradleException("Layer boundaries are broken (see docs/ARCHITECTURE.md):\n" + violations.joinToString("\n") { "  $it" })
        }
        logger.lifecycle("Checked ${modules.get().size} modules and ${dependencies.get().size} module dependencies against the layer rules.")
    }
}
