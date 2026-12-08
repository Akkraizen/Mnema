package dev.akkraizen.mnema.core.rotation

import kotlin.test.Test
import kotlin.test.assertNotNull

class WorkflowCodecFuzzTest {
    private val documents = listOf(
        WorkflowDocument.TelegramNumberRecord("account", "+10000000001", numberId = "number", checkedAtMillis = 1_700_000_000_000),
        WorkflowDocument.ReminderIndex(listOf(WorkflowDocument.ReminderEntry("key", "reminder", 1_800_000_000_000))),
        WorkflowDocument.TelegramApi(12345, ByteArray(16) { it.toByte() }),
        WorkflowDocument.RotationPolicyRecord(listOf(WorkflowDocument.TagRotationRecord("work", 90))),
        WorkflowDocument.TravelTagsRecord(listOf("work", "banking")),
    )

    @Test
    fun `a mutated workflow document is either readable or ignored`() {
        for (document in documents) {
            val encoded = WorkflowCodec.encode(document)
            assertNotNull(WorkflowCodec.decode(encoded))
            ByteMutations.of(encoded).forEach { WorkflowCodec.decode(it) }
        }
    }
}
