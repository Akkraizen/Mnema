package dev.akkraizen.mnema.presentation.items

data class DetailField(
    val id: FieldId,
    val value: String?,
    val secret: Boolean,
    val revealed: Boolean,
    val secretLength: Int = 0,
) {
    override fun toString(): String = "DetailField(id=$id, secret=$secret, revealed=$revealed)"
}
