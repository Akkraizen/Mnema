package dev.akkraizen.mnema.core.model

import dev.akkraizen.mnema.core.common.Utf8
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ByteArraySerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

internal object SecretSerializer : KSerializer<Secret> {
    private val bytes = ByteArraySerializer()

    override val descriptor: SerialDescriptor = SerialDescriptor("dev.akkraizen.mnema.core.model.Secret", bytes.descriptor)

    override fun serialize(encoder: Encoder, value: Secret) {
        val encoded = value.read { Utf8.encode(it) }
        try {
            encoder.encodeSerializableValue(bytes, encoded)
        } finally {
            encoded.fill(0)
        }
    }

    override fun deserialize(decoder: Decoder): Secret {
        val encoded = decoder.decodeSerializableValue(bytes)
        try {
            return Secret.takeOwnership(Utf8.decode(encoded))
        } finally {
            encoded.fill(0)
        }
    }
}
