package dev.akkraizen.mnema.core.graph.audit

object CommonPasswords {
    private val WORDS = listOf(
        "123456", "123456789", "12345678", "12345", "1234567", "1234567890", "1234", "111111", "000000", "123123",
        "654321", "666666", "121212", "112233", "123321", "777777", "555555", "987654321", "qwerty", "qwerty123",
        "qwertyuiop", "1q2w3e4r", "1q2w3e", "1qaz2wsx", "zaq12wsx", "asdfgh", "asdfghjkl", "zxcvbnm", "password", "password1",
        "password123", "passw0rd", "p@ssw0rd", "admin", "admin123", "root", "letmein", "welcome", "welcome1", "login",
        "master", "dragon", "monkey", "football", "baseball", "iloveyou", "princess", "sunshine", "shadow", "superman",
        "batman", "trustno1", "abc123", "abcd1234", "qazwsx", "secret", "default", "changeme", "test", "test123",
        "guest", "hello", "hello123", "freedom", "whatever", "starwars", "pokemon", "michael", "jessica", "charlie",
        "123qwe", "qwe123", "1qazxsw2", "q1w2e3r4", "q1w2e3r4t5", "parol", "parol123", "privet", "natasha", "marina",
        "zxcvbn", "ytrewq", "computer", "internet", "samsung", "google", "apple", "killer", "hunter", "ranger",
    )

    fun contains(password: CharArray): Boolean = WORDS.any { word ->
        word.length == password.size && word.indices.all { word[it] == password[it].lowercaseChar() }
    }
}
