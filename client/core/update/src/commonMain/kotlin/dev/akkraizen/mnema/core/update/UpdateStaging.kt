package dev.akkraizen.mnema.core.update

interface UpdateStaging {
    fun create(name: String): UpdateFile

    fun existing(name: String): UpdateFile?

    fun clear()
}
