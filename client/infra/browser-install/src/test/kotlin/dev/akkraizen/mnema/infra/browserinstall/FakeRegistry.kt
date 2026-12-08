package dev.akkraizen.mnema.infra.browserinstall

class FakeRegistry : WindowsRegistry {
    val values = mutableMapOf<Triple<RegistryHive, String, String>, String>()

    fun put(hive: RegistryHive, path: String, name: String, value: String) {
        values[Triple(hive, path.lowercase(), name)] = value
    }

    override fun readString(hive: RegistryHive, path: String, name: String): String? = values[Triple(hive, path.lowercase(), name)]

    override fun subkeys(hive: RegistryHive, path: String): List<String> {
        val prefix = path.lowercase() + "\\"
        return values.keys
            .filter { it.first == hive && it.second.startsWith(prefix) }
            .map { it.second.removePrefix(prefix).substringBefore('\\') }
            .distinct()
    }

    override fun writeDefault(hive: RegistryHive, path: String, value: String) = put(hive, path, WindowsRegistry.DEFAULT_VALUE, value)

    override fun deleteKey(hive: RegistryHive, path: String) {
        values.keys.removeAll { it.first == hive && it.second == path.lowercase() }
    }
}
