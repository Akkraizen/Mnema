internal fun findArchitectureViolations(
    modules: List<String>,
    dependencies: List<ModuleDependency>,
    rules: List<LayerRule> = LAYER_RULES,
    testOnlyModules: Set<String> = TEST_ONLY_MODULES,
): List<String> {
    val modulesWithoutRule = modules
        .filter { module -> rules.none { it.appliesTo(module) } }
        .map { "$it has no layer rule" }
    val forbiddenDependencies = dependencies
        .filter { edge ->
            val rule = rules.firstOrNull { it.appliesTo(edge.module) }
            edge.dependency in testOnlyModules || (rule != null && !rule.permits(edge.dependency))
        }
        .map { it.encode() }
    return modulesWithoutRule + forbiddenDependencies
}
