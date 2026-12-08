package dev.akkraizen.mnema.core.crypto

enum class RecordKind(val code: Int) {
    ITEM(1),
    GRAPH(2),
    WORKFLOW(3),
    HEADER(4),
    ;

    companion object {
        fun fromCode(code: Int): RecordKind =
            entries.firstOrNull { it.code == code } ?: throw CryptoException.MalformedData("unknown record kind $code")
    }
}
