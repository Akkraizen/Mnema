package dev.akkraizen.mnema.infra.autofill

import kotlin.test.Test
import kotlin.test.assertEquals

class FieldKindTest {
    @Test
    fun `fields are recognised by hints, input types and ids`() {
        assertEquals(FieldKind.PASSWORD, FieldKind.classify(listOf("password"), 0, null, null))
        assertEquals(FieldKind.USERNAME, FieldKind.classify(listOf("emailAddress"), 0, null, null))
        assertEquals(FieldKind.PASSWORD, FieldKind.classify(emptyList(), 0x00000081, null, null))
        assertEquals(FieldKind.USERNAME, FieldKind.classify(emptyList(), 0x00000021, null, null))
        assertEquals(FieldKind.USERNAME, FieldKind.classify(emptyList(), 1, "login_field", null))
        assertEquals(FieldKind.PASSWORD, FieldKind.classify(emptyList(), 1, null, "Пароль"))
        assertEquals(FieldKind.OTHER, FieldKind.classify(emptyList(), 1, "search", "Поиск"))
    }
}
