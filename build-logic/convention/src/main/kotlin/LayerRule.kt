internal class LayerRule(module: String, allowed: List<String>? = null, denied: List<String> = emptyList()) {
    private val module = Regex(module)
    private val allowed = allowed?.map(::Regex)
    private val denied = denied.map(::Regex)

    fun appliesTo(path: String): Boolean = module.matches(path)

    fun permits(dependency: String): Boolean =
        denied.none { it.matches(dependency) } && (allowed == null || allowed.any { it.matches(dependency) })
}
