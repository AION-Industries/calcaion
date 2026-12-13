package com.aion.calculator.core.engine

import java.math.BigInteger

/** The widths the programmer tool offers. The width is part of the displayed state, never a hidden default. */
enum class BitWidth(val bits: Int) {
    W8(8),
    W16(16),
    W32(32),
    W64(64),
}

/** The bases the programmer grid shows together. [radix] is the `BigInteger` radix of the same number. */
enum class Base(val radix: Int) {
    HEX(16),
    OCTAL(8),
    DECIMAL(10),
    BINARY(2),
}

/**
 * Exact-width bit arithmetic for the programmer tool (Phase 4).
 *
 * **Widths are explicit and values wrap, rather than overflow refusing.** A bit pattern means nothing
 * until its width is stated — `0xFF` is `-1` signed at 8 bits and `255` unsigned at any width — so the
 * width lives in the tool's state and is shown beside the grid. Wrapping instead of refusing is what
 * makes two's-complement entry possible at all: typing `-1` at 8 bits must produce the `FF` row, and
 * typing `256` there produces `0`, the same masking every hardware register performs.
 *
 * **Everything is [BigInteger], and there is no `Long` anywhere in this file.** At 64 bits the all-ones
 * pattern is `18446744073709551615`, one past `Long.MAX_VALUE`; a `Long` mask would already be negative
 * before the first operation ran. The expression engine stays decimal (`BigDecimal`) and gains no bit
 * operators: a width cannot be stated inside an expression, so it belongs to this tool's state instead.
 *
 * Every function answers **normalized bits** — the value kept inside `[0, 2^bits)` — except [signed],
 * which answers the signed reading of those bits. [parse] is the one refusal in the file, and it answers
 * `null` rather than throwing because an entry field half-typed (`"-"`, `"12A"`) is ordinary typing, not
 * an error state.
 */
object ProgrammerMath {

    /** All ones at [width]: `2^bits - 1`, built so 64 bits never passes through a signed type. */
    fun mask(width: BitWidth): BigInteger =
        BigInteger.ONE.shiftLeft(width.bits).subtract(BigInteger.ONE)

    /** Keeps only the low [width] bits of [value] — the hardware register's behaviour, stated once. */
    fun normalize(value: BigInteger, width: BitWidth): BigInteger = value.and(mask(width))

    /**
     * Parses [text] in [base] and normalizes to [width]. Strict: an optional leading `-`, at least one
     * digit, and every digit legal in the base — `"8"` in octal or `"12A"` in decimal is `null`, as is a
     * leading `+`. The magnitude parses at any size and only then normalizes, so `-255` at 8 bits is `1`.
     */
    fun parse(text: String, base: Base, width: BitWidth): BigInteger? {
        val negative = text.startsWith("-")
        val digits = if (negative) text.substring(1) else text
        if (digits.isEmpty()) return null
        if (digits.any { digitValue(it, base) == null }) return null
        val magnitude = try {
            BigInteger(digits, base.radix)
        } catch (_: NumberFormatException) {
            return null
        }
        return normalize(if (negative) magnitude.negate() else magnitude, width)
    }

    private fun digitValue(c: Char, base: Base): Int? {
        val value = when (c) {
            in '0'..'9' -> c - '0'
            in 'a'..'f' -> c - 'a' + 10
            in 'A'..'F' -> c - 'A' + 10
            else -> return null
        }
        return value.takeIf { it < base.radix }
    }

    /** The signed two's-complement reading of [bits] at [width]: the sign bit contributes `-2^bits`. */
    fun signed(bits: BigInteger, width: BitWidth): BigInteger {
        val unsigned = normalize(bits, width)
        return if (unsigned.testBit(width.bits - 1)) {
            unsigned.subtract(BigInteger.ONE.shiftLeft(width.bits))
        } else {
            unsigned
        }
    }

    /** The unsigned reading of [bits] at [width] — the bits themselves, zero-extended. */
    fun unsigned(bits: BigInteger, width: BitWidth): BigInteger = normalize(bits, width)

    /**
     * The grid's rendering: zero-padded to the width's digit count (hex `bits/4`, octal `ceil(bits/3)`,
     * binary `bits`) because a grid column aligns by digit position. Decimal is the exception — a
     * padded decimal column would read as leading zeroes nobody asked for.
     */
    fun formatUnsigned(bits: BigInteger, width: BitWidth, base: Base): String {
        val padLength = when (base) {
            Base.HEX -> width.bits / 4
            Base.OCTAL -> (width.bits + 2) / 3
            Base.BINARY -> width.bits
            Base.DECIMAL -> 0
        }
        val rendered = unsigned(bits, width).toString(base.radix).uppercase()
        return if (padLength == 0) rendered else rendered.padStart(padLength, '0')
    }

    /** The unpadded unsigned rendering an operation writes back into an entry field. */
    fun formatEntry(bits: BigInteger, width: BitWidth, base: Base): String =
        unsigned(bits, width).toString(base.radix).uppercase()

    fun band(a: BigInteger, b: BigInteger, width: BitWidth): BigInteger =
        normalize(a, width).and(normalize(b, width))

    fun bor(a: BigInteger, b: BigInteger, width: BitWidth): BigInteger =
        normalize(a, width).or(normalize(b, width))

    fun bxor(a: BigInteger, b: BigInteger, width: BitWidth): BigInteger =
        normalize(a, width).xor(normalize(b, width))

    /** Bitwise NOT within the width: flip every bit the width has, and no bit it has not. */
    fun bnot(a: BigInteger, width: BitWidth): BigInteger = normalize(a, width).xor(mask(width))

    /**
     * Left shift, then mask. A shift at or past the width is answered `0` without shifting — shifting a
     * `BigInteger` by two billion places would try to allocate the answer nobody will ever read.
     * A negative shift is a caller error, not a refusal: the keypad can never produce one.
     */
    fun shl(a: BigInteger, shift: Int, width: BitWidth): BigInteger {
        require(shift >= 0) { "shift must not be negative" }
        if (shift >= width.bits) return BigInteger.ZERO
        return normalize(normalize(a, width).shiftLeft(shift), width)
    }

    /** Right shift bringing in zeroes. Past the width every bit has left: `0`. */
    fun shrLogical(a: BigInteger, shift: Int, width: BitWidth): BigInteger {
        require(shift >= 0) { "shift must not be negative" }
        if (shift >= width.bits) return BigInteger.ZERO
        return normalize(a, width).shiftRight(shift)
    }

    /**
     * Right shift keeping the sign, via the signed reading: `BigInteger.shiftRight` sign-extends, so a
     * shift past the width saturates to all-ones or all-zeroes with the sign — never a wrap to the
     * opposite sign.
     */
    fun shrArithmetic(a: BigInteger, shift: Int, width: BitWidth): BigInteger {
        require(shift >= 0) { "shift must not be negative" }
        return normalize(signed(a, width).shiftRight(shift), width)
    }
}
