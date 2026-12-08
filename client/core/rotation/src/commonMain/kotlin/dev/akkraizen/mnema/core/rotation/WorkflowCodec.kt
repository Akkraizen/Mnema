package dev.akkraizen.mnema.core.rotation

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.cbor.Cbor

@OptIn(ExperimentalSerializationApi::class)
object WorkflowCodec {
    private val cbor = Cbor {
        ignoreUnknownKeys = true
        alwaysUseByteString = true
    }

    fun encode(document: WorkflowDocument): ByteArray = cbor.encodeToByteArray(WorkflowDocument.serializer(), document)

    fun decode(bytes: ByteArray): WorkflowDocument? = try {
        cbor.decodeFromByteArray(WorkflowDocument.serializer(), bytes)
    } catch (error: SerializationException) {
        null
    } catch (error: IllegalArgumentException) {
        null
    } catch (error: IndexOutOfBoundsException) {
        null
    } catch (error: IllegalStateException) {
        null
    }
}
