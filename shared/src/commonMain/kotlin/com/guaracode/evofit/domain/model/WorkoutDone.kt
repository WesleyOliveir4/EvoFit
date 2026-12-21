package com.guaracode.evofit.domain.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object SafeLongSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("SafeLong", PrimitiveKind.LONG)

    override fun deserialize(decoder: Decoder): Long {
        return try {
            decoder.decodeLong()
        } catch (_: Exception) {
            try {
                decoder.decodeInt().toLong()
            } catch (_: Exception) {
                try {
                    decoder.decodeDouble().toLong()
                } catch (_: Exception) {
                    0L
                }
            }
        }
    }

    override fun serialize(encoder: Encoder, value: Long) {
        encoder.encodeLong(value)
    }
}

@Serializable
data class WorkoutDone(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val date: String = "",
    val exercisesByGroup: List<WorkoutGroup> = emptyList(),
    val time: String = "",
    @Serializable(with = SafeLongSerializer::class)
    val createdAt: Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
)

data class WorkoutDoneHistory(
    val userId: String = "",
    val history: List<WorkoutDone> = emptyList()
)
