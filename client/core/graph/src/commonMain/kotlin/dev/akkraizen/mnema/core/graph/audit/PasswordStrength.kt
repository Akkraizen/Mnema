package dev.akkraizen.mnema.core.graph.audit

import kotlin.math.log2

object PasswordStrength {
    private const val LOWERCASE = 26
    private const val UPPERCASE = 26
    private const val DIGITS = 10
    private const val SYMBOLS = 33

    fun estimateBits(password: CharArray): Double {
        if (password.isEmpty() || CommonPasswords.contains(password)) return 0.0
        var pool = 0
        if (password.any { it.isLowerCase() }) pool += LOWERCASE
        if (password.any { it.isUpperCase() }) pool += UPPERCASE
        if (password.any { it.isDigit() }) pool += DIGITS
        if (password.any { !it.isLetterOrDigit() }) pool += SYMBOLS
        val effectiveLength = password.size - predictableSteps(password) / 2.0
        return effectiveLength * log2(pool.toDouble())
    }

    private fun predictableSteps(password: CharArray): Int {
        var predictable = 0
        for (index in 1 until password.size) {
            val step = password[index].code - password[index - 1].code
            if (step in -1..1) predictable++
        }
        return predictable
    }
}
