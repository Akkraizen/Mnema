package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerializationException
import kotlinx.serialization.cbor.Cbor

object ItemCodec {
    const val CURRENT_VERSION = 1

    private val cbor = Cbor {
        alwaysUseByteString = true
    }

    fun encode(item: Item): ByteArray =
        cbor.encodeToByteArray(ItemDocument.serializer(), ItemDocument(CURRENT_VERSION, item.payload, item.createdAtMillis, item.updatedAtMillis, item.deletedAtMillis, item.favorite, item.tags, item.attachments, item.status))

    fun decode(id: ItemId, bytes: ByteArray): Item {
        val document = try {
            cbor.decodeFromByteArray(ItemDocument.serializer(), bytes)
        } catch (error: SerializationException) {
            throw MalformedItemException("the payload is not a valid item document")
        } catch (error: IllegalArgumentException) {
            throw MalformedItemException("the payload holds an invalid value")
        } catch (error: IndexOutOfBoundsException) {
            throw MalformedItemException("the payload is truncated")
        } catch (error: IllegalStateException) {
            throw MalformedItemException("the payload is not a valid item document")
        }
        if (document.version != CURRENT_VERSION) {
            document.payload.wipe()
            document.attachments.forEach { it.wipe() }
            throw MalformedItemException("unsupported item version ${document.version}")
        }
        return Item(id, document.payload, document.createdAtMillis, document.updatedAtMillis, document.deletedAtMillis, document.favorite, ItemTags.normalize(document.tags), document.status, document.attachments.distinctBy { it.id })
    }
}
