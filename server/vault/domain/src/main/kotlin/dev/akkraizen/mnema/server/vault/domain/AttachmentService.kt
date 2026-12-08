package dev.akkraizen.mnema.server.vault.domain

class AttachmentService(private val attachments: AttachmentRepository) {
    suspend fun ids(): List<String> = attachments.ids()

    suspend fun read(id: String): ByteArray = attachments.read(checked(id)) ?: throw AppError.NotFound()

    suspend fun put(id: String, content: ByteArray) {
        if (content.isEmpty() || content.size > MAX_BYTES) throw AppError.Invalid()
        val known = attachments.ids()
        if (checked(id) !in known && known.size >= MAX_ATTACHMENTS) throw AppError.Invalid()
        attachments.put(id, content)
    }

    suspend fun delete(id: String) {
        if (!attachments.delete(checked(id))) throw AppError.NotFound()
    }

    private fun checked(id: String): String {
        if (!ID.matches(id)) throw AppError.Invalid()
        return id
    }

    companion object {
        const val MAX_BYTES = 10 * 1024 * 1024 + 1024
        const val MAX_ATTACHMENTS = 2000
        private val ID = Regex("[0-9a-f]{32}")
    }
}
