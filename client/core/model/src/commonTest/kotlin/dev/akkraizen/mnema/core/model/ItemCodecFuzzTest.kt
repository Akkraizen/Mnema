package dev.akkraizen.mnema.core.model

import kotlin.test.Test

class ItemCodecFuzzTest {
    private val id = ItemId.parse("6f1c2a3b-4d5e-4f60-8a7b-9c0d1e2f3a4b")

    private val samples: List<ItemPayload> = listOf(
        Login(
            title = "Example mail",
            username = "owner@example.test",
            password = Secret.fromText("generated-Password-1"),
            urls = listOf("https://mail.example.test"),
            totp = Totp(Secret.fromText("JBSWY3DPEHPK3PXP")),
            notes = Secret.fromText("пароль от почты"),
            rotationDays = 90,
        ),
        Card("Card", "Owner Name", Secret.fromText("4111111111111111"), 12, 2030, Secret.fromText("123"), null),
        PhoneNumber("Virtual number", "+10000000001", provider = "manual", expiresAtMillis = 1_800_000_000_000),
    )

    @Test
    fun `a mutated item document is rejected only as a malformed item`() {
        for (payload in samples) {
            val encoded = ItemCodec.encode(Item(id = id, payload = payload, createdAtMillis = 1_700_000_000_000, updatedAtMillis = 1_700_000_100_000, tags = listOf("work")))
            ByteMutations.rejectOnlyWith<MalformedItemException>(encoded) { ItemCodec.decode(id, it) }
        }
    }
}
