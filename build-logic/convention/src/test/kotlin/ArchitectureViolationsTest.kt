import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArchitectureViolationsTest {
    private fun violations(vararg edges: Pair<String, String>, modules: List<String> = edges.flatMap { it.toList() }.distinct()) =
        findArchitectureViolations(modules, edges.map { ModuleDependency(it.first, it.second) })

    @Test
    fun `core may depend on lower core modules`() {
        assertTrue(violations(":client:core:vault" to ":client:core:crypto", ":client:core:model" to ":client:core:common").isEmpty())
    }

    @Test
    fun `core must not depend on infrastructure`() {
        assertEquals(
            listOf(":client:core:vault -> :client:infra:database"),
            violations(":client:core:vault" to ":client:infra:database"),
        )
    }

    @Test
    fun `core must not depend on the protocol`() {
        assertEquals(
            listOf(":client:core:sync -> :shared:protocol"),
            violations(":client:core:sync" to ":shared:protocol"),
        )
    }

    @Test
    fun `lower core modules must not depend on higher ones`() {
        assertEquals(
            listOf(":client:core:crypto -> :client:core:vault"),
            violations(":client:core:crypto" to ":client:core:vault"),
        )
    }

    @Test
    fun `infrastructure must not depend on other infrastructure`() {
        assertEquals(
            listOf(":client:infra:sync-client -> :client:infra:database"),
            violations(":client:infra:sync-client" to ":client:infra:database"),
        )
    }

    @Test
    fun `presentation must not depend on infrastructure or ui`() {
        assertEquals(
            listOf(":client:presentation:items -> :client:infra:database", ":client:presentation:items -> :client:ui"),
            violations(":client:presentation:items" to ":client:infra:database", ":client:presentation:items" to ":client:ui"),
        )
    }

    @Test
    fun `ui must not depend on the shell or infrastructure`() {
        assertEquals(
            listOf(":client:ui -> :client:app:shell", ":client:ui -> :client:infra:clipboard"),
            violations(":client:ui" to ":client:app:shell", ":client:ui" to ":client:infra:clipboard"),
        )
    }

    @Test
    fun `ui may depend on presentation`() {
        assertTrue(violations(":client:ui" to ":client:presentation:unlock").isEmpty())
    }

    @Test
    fun `shell must not depend on ui`() {
        assertEquals(listOf(":client:app:shell -> :client:ui"), violations(":client:app:shell" to ":client:ui"))
    }

    @Test
    fun `production code must not depend on test fakes`() {
        assertEquals(
            listOf(":client:app:desktop -> :client:core:testing"),
            violations(":client:app:desktop" to ":client:core:testing"),
        )
    }

    @Test
    fun `server api may use the protocol but domain may not`() {
        assertEquals(
            listOf(":server:vault:domain -> :shared:protocol"),
            violations(":server:vault:api" to ":shared:protocol", ":server:vault:domain" to ":shared:protocol"),
        )
    }

    @Test
    fun `server data must not depend on api`() {
        assertEquals(listOf(":server:vault:data -> :server:vault:api"), violations(":server:vault:data" to ":server:vault:api"))
    }

    @Test
    fun `shared modules must not depend on client or server`() {
        assertEquals(listOf(":shared:protocol -> :client:core:model"), violations(":shared:protocol" to ":client:core:model"))
    }

    @Test
    fun `client apps must not depend on the server`() {
        assertEquals(listOf(":client:app:desktop -> :server:vault:domain"), violations(":client:app:desktop" to ":server:vault:domain"))
    }

    @Test
    fun `a module without a layer rule is reported`() {
        assertEquals(listOf(":client:extras has no layer rule"), violations(modules = listOf(":client:extras", ":client:core:model")))
    }

    @Test
    fun `dependency encoding round trips`() {
        val dependency = ModuleDependency(":client:ui", ":client:presentation:items")
        assertEquals(dependency, ModuleDependency.decode(dependency.encode()))
    }
}
