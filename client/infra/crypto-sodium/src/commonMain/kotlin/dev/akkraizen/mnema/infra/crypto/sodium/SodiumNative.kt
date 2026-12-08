package dev.akkraizen.mnema.infra.crypto.sodium

internal expect fun callSodiumInt(function: String, arguments: Array<Any>): Int

internal expect fun callSodiumSizeT(function: String): Long

internal expect val sodiumSizeTBytes: Int

internal fun sizeT(value: Long): Any {
    if (sodiumSizeTBytes == Long.SIZE_BYTES) return value
    val narrowed = value.toInt()
    require(narrowed.toLong() == value) { "Value does not fit in size_t" }
    return narrowed
}
