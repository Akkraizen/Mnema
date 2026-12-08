package dev.akkraizen.mnema.core.crypto

internal enum class KeyPurpose(val subkeyId: Int, val context: String) {
    WRAP(1, "mnemaenc"),
    AUTH(2, "mnemaaut"),
    ITEM(1, "mnemaitm"),
    GRAPH(2, "mnemagrp"),
    WORKFLOW(3, "mnemaflw"),
}
