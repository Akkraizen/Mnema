internal data class ModuleDependency(val module: String, val dependency: String) {
    fun encode(): String = "$module$SEPARATOR$dependency"

    override fun toString(): String = encode()

    companion object {
        private const val SEPARATOR = " -> "

        fun decode(encoded: String): ModuleDependency {
            val (module, dependency) = encoded.split(SEPARATOR)
            return ModuleDependency(module, dependency)
        }
    }
}
