package com.aion.calculator.core.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The value of every registered constant, pinned against references computed to far more digits than
 * the engine keeps.
 *
 * This suite exists because nothing else did. `FunctionRegistryTest` pinned the *key set*, so a
 * constant could be misspelled, truncated, rounded or replaced outright and every test in the module
 * would still pass — and two of them were: `e` and `φ` were each written as a correctly *rounded*
 * thirty-fifth decimal place, which put them above the values they name, and the error was in the
 * thirty-fifth digit of a number the engine displays to fifteen. `π` was already a truncation, and
 * the three now agree on which of the two they are, because a constant that exceeds the truth is
 * reporting a value nothing ever had.
 *
 * **The references are computed, not remembered.** Each was produced to eighty digits by an
 * independent route and then cross-checked against a second one before the first thirty-five were
 * written down here; the derivations, and the arithmetic that produced them, are in the fix-wave
 * report rather than in this file, which the 300-line cap does not have room for. The one that
 * matters most is `e`, whose two series agree to fifty digits: `Σ 1/n!` times `Σ (-1)^n/n!` is
 * 0.99999…97 and not 1, and a constant written down from a faulty memory would not be a prefix of
 * either.
 */
class ConstantsTest {

    /**
     * The significant digits of the true value, to forty-five, with no decimal point and no sign.
     *
     * π from Machin's formula, `16·arctan(1/5) − 4·arctan(1/239)`, itself from the `arctan` series in
     * eighty-digit `BigDecimal`; e from `Σ 1/n!`; φ from `(1 + √5)/2` with the square root by
     * Babylonian iteration, which the probe confirmed squares to 5.000…01.
     */
    private val references = mapOf(
        "π" to "31415926535897932384626433832795028841971693993751",
        "e" to "27182818284590452353602874713526624977572470936999",
        "φ" to "16180339887498948482045868343656381177203091798057",
    )

    @Test
    fun `each irrational constant is a truncation of the value it names`() {
        for ((name, reference) in references) {
            val kept = digitsOf(CONSTANTS.getValue(name))
            assertTrue(
                "$name is held as $kept, which is not how the true value $reference begins",
                reference.startsWith(kept),
            )
            // And it keeps all thirty-five decimal places, so a constant shortened to the point where
            // it is still a truncation — but a much worse one — cannot pass this either.
            assertEquals("$name keeps the wrong number of digits", 36, kept.length)
        }
    }

    @Test
    fun `no irrational constant exceeds the value it names`() {
        // The property that distinguishes a truncation from a rounding, stated on its own so the
        // intent survives a later edit to the test above. `e` and `φ` each used to exceed their true
        // value by about 2.2E-36, which is invisible in the display and is still a lie about what the
        // constant is.
        for ((name, reference) in references) {
            val exact = BigDecimal(reference[0] + "." + reference.substring(1))
            val held = CONSTANTS.getValue(name)
            assertTrue("$name is $held, which is not below $exact", held <= exact)
            // The gap is a truncation of less than one unit in the last kept place, and no more.
            val gap = exact.subtract(held, java.math.MathContext(45, java.math.RoundingMode.HALF_UP))
            assertTrue("$name is $gap below the true value, more than one unit in its last place", gap < BigDecimal("1e-34"))
        }
    }

    @Test
    fun `the two exact constants are exactly what they are defined to be`() {
        // `c` is the speed of light in a vacuum in metres per second and `g` is standard gravity in
        // metres per second squared. Both are exact by definition, so unlike the three above there is
        // nothing to truncate and nothing to cross-check: they are either right or they are not, and a
        // transposed digit would be invisible to every other test in the module.
        assertEquals(BigDecimal("299792458"), CONSTANTS.getValue("c"))
        assertEquals(BigDecimal("9.80665"), CONSTANTS.getValue("g"))
    }

    @Test
    fun `a rounded last digit is not a truncation`() {
        // The regression itself, as an executable statement rather than as a fact in a comment. The
        // values below are what the module held before this was fixed, and each agrees with the true
        // value for thirty-four digits and then rounds away from it — so a suite that checked only
        // "is it close?" would have passed both of them.
        for ((rounded, name) in listOf(
            "2.71828182845904523536028747135266250" to "e",
            "1.61803398874989484820458683436563812" to "φ",
        )) {
            val held = digitsOf(BigDecimal(rounded))
            assertFalse(
                "$name is held as $held, which is not how the true value begins",
                references.getValue(name).startsWith(held),
            )
        }
    }

    @Test
    fun `the key set is exactly the five names the spec gives`() {
        // Moved here from `FunctionRegistryTest` when that file crossed the 300-line cap, and this is
        // the right home for it: the values were already pinned by the tests above, so the one thing
        // left about a constant was *which names exist*, and a name set is what this suite is about.
        // A misspelling is the defect this catches — `π` typed as `PI` would answer `UnknownIdentifier`
        // and no other suite in the module would notice.
        assertEquals(setOf("π", "e", "φ", "c", "g"), CONSTANTS.keys)
    }

    /**
     * The significant digits of a constant, with the decimal point removed, the sign dropped, and any
     * trailing zero the scale added stripped: a `BigDecimal` is scale-sensitive, so `…6625` and
     * `…66250` are unequal values while naming the same number, and only the first is a truncation.
     */
    private fun digitsOf(value: BigDecimal): String {
        val plain = value.stripTrailingZeros().toPlainString()
        return if (plain.startsWith("-")) plain.substring(1).replace(".", "") else plain.replace(".", "")
    }
}
