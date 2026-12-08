package dev.akkraizen.mnema.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

internal class SeparatorTransformation(private val format: (String) -> String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        val shown = format(original)
        val toShown = IntArray(original.length + 1)
        val toOriginal = IntArray(shown.length + 1)
        var source = 0
        for (index in shown.indices) {
            toOriginal[index] = source
            if (source < original.length && shown[index] == original[source]) {
                toShown[source] = index
                source++
            }
        }
        toShown[original.length] = shown.length
        toOriginal[shown.length] = original.length
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = toShown[offset.coerceIn(0, original.length)]

            override fun transformedToOriginal(offset: Int): Int = toOriginal[offset.coerceIn(0, shown.length)]
        }
        return TransformedText(AnnotatedString(shown), mapping)
    }

    override fun equals(other: Any?): Boolean = other is SeparatorTransformation && other.format == format

    override fun hashCode(): Int = format.hashCode()
}
