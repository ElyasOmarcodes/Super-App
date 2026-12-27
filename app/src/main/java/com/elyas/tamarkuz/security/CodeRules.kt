package com.elyas.tamarkuz.security

import java.security.SecureRandom

enum class LockType(val label: String) { PIN("شمېرې"), PATTERN("بڼه (نقشه)"), PASSWORD("پټنوم") }

/** The pure rules around codes: what is too weak, how long to wait after mistakes, what a recovery code looks like. */
object CodeRules {
    val PIN_LENGTHS = listOf(4, 6, 8)
    const val MIN_PATTERN = 4
    const val MIN_PASSWORD = 6
    const val FREE_ATTEMPTS = 5

    // No 0/O, 1/I/L: the code is copied by hand from a screen to paper and back.
    private const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"

    /** @return why the code is refused, or null when it is good enough. */
    fun weakness(type: LockType, code: String): String? = when (type) {
        LockType.PIN -> when {
            code.toSet().size == 1 -> "ټولې شمېرې یو شان دي — بل کوډ وټاکئ"
            isSequence(code) -> "پرله پسې شمېرې اسانه اټکل کېږي — بل کوډ وټاکئ"
            code.length % 2 == 0 && code.take(code.length / 2) == code.drop(code.length / 2) ->
                "تکراري کوډ دی — بل کوډ وټاکئ"
            else -> null
        }
        LockType.PATTERN -> if (code.length < MIN_PATTERN) "لږ تر لږه $MIN_PATTERN ټکي سره ونښلوئ" else null
        LockType.PASSWORD -> when {
            code.length < MIN_PASSWORD -> "لږ تر لږه $MIN_PASSWORD توري ولیکئ"
            code.toSet().size < 3 -> "ډېر ساده پټنوم دی — بل وټاکئ"
            else -> null
        }
    }

    private fun isSequence(code: String): Boolean {
        val steps = code.zipWithNext { a, b -> b - a }.toSet()
        return steps == setOf(1) || steps == setOf(-1)
    }

    /** 0 to 3, for the meter under the password field. */
    fun strength(code: String): Int {
        val kinds = listOf(code.any { it.isDigit() }, code.any { it.isLowerCase() }, code.any { it.isUpperCase() }, code.any { !it.isLetterOrDigit() }).count { it }
        return when {
            code.length < MIN_PASSWORD -> 0
            code.length >= 12 || (code.length >= 8 && kinds >= 3) -> 3
            code.length >= 8 || kinds >= 2 -> 2
            else -> 1
        }
    }

    /** The wait after [fails] wrong codes in a row. Grows, so guessing thousands of codes takes months. */
    fun waitAfter(fails: Int): Long = when {
        fails < FREE_ATTEMPTS -> 0
        fails == FREE_ATTEMPTS -> 30_000L
        fails == FREE_ATTEMPTS + 1 -> 60_000L
        fails == FREE_ATTEMPTS + 2 -> 5 * 60_000L
        fails == FREE_ATTEMPTS + 3 -> 15 * 60_000L
        else -> 30 * 60_000L
    }

    /**
     * What is left of a wait. Measured on the clock that runs since boot, so
     * changing the date does not shorten it; a reboot starts it again.
     */
    fun remaining(wait: Long, startedAt: Long, startedBoot: Int, now: Long, boot: Int): Long = when {
        wait <= 0 -> 0
        boot != startedBoot || now < startedAt -> wait
        else -> (startedAt + wait - now).coerceAtLeast(0)
    }

    /** Twelve characters in three groups: about 59 bits, far beyond guessing. */
    fun newRecoveryCode(random: SecureRandom = SecureRandom()): String =
        (1..12).map { ALPHABET[random.nextInt(ALPHABET.length)] }.chunked(4).joinToString("-") { it.joinToString("") }

    fun normalizeRecovery(input: String) = input.uppercase().filter { it in ALPHABET }

    private val PACKAGE = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")

    /** Accepts a bare package name or a Play Store link and returns the package, or null. */
    fun parsePackage(input: String): String? {
        val text = input.trim()
        val candidate = Regex("[?&]id=([^&#\\s]+)").find(text)?.groupValues?.get(1) ?: text
        return candidate.takeIf { PACKAGE.matches(it) }
    }
}
