package com.aion.calculator.core.engine

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ProgrammerMathTest {

    private fun bi(text: String): BigInteger = BigInteger(text)

    @Test
    fun `normalize masks every value to the width`() {
        // 256 = 0x100: kept to 8 bits it is exactly 0. -1 in 8-bit two's complement is 255.
        assertEquals(bi("0"), ProgrammerMath.normalize(bi("256"), BitWidth.W8))
        assertEquals(bi("255"), ProgrammerMath.normalize(bi("-1"), BitWidth.W8))
        assertEquals(bi("1"), ProgrammerMath.normalize(bi("-255"), BitWidth.W8))
        assertEquals(bi("255"), ProgrammerMath.mask(BitWidth.W8))
        assertEquals(bi("18446744073709551615"), ProgrammerMath.mask(BitWidth.W64))
    }

    @Test
    fun `signed and unsigned views of minus one agree at every width`() {
        // -1 is all-ones at every width: signed it reads -1, unsigned 2^bits - 1, by construction.
        for (width in BitWidth.entries) {
            val bits = ProgrammerMath.normalize(bi("-1"), width)
            assertEquals(bi("-1"), ProgrammerMath.signed(bits, width))
            assertEquals(ProgrammerMath.mask(width), ProgrammerMath.unsigned(bits, width))
        }
        assertEquals(bi("4294967295"), ProgrammerMath.unsigned(ProgrammerMath.normalize(bi("-1"), BitWidth.W32), BitWidth.W32))
    }

    @Test
    fun `the minus-one grid row at 8 bits`() {
        val bits = ProgrammerMath.normalize(bi("-1"), BitWidth.W8)
        assertEquals("FF", ProgrammerMath.formatUnsigned(bits, BitWidth.W8, Base.HEX))
        assertEquals("377", ProgrammerMath.formatUnsigned(bits, BitWidth.W8, Base.OCTAL))
        assertEquals("-1", ProgrammerMath.signed(bits, BitWidth.W8).toString())
        assertEquals("255", ProgrammerMath.unsigned(bits, BitWidth.W8).toString())
        assertEquals("11111111", ProgrammerMath.formatUnsigned(bits, BitWidth.W8, Base.BINARY))
    }

    @Test
    fun `the minus-one grid row at 64 bits`() {
        val bits = ProgrammerMath.normalize(bi("-1"), BitWidth.W64)
        assertEquals("F".repeat(16), ProgrammerMath.formatUnsigned(bits, BitWidth.W64, Base.HEX))
        // ceil(64/3) = 22 octal digits: one top digit of 1 (the top 2 bits) then 21 groups of 7.
        assertEquals("1" + "7".repeat(21), ProgrammerMath.formatUnsigned(bits, BitWidth.W64, Base.OCTAL))
        assertEquals("18446744073709551615", ProgrammerMath.formatUnsigned(bits, BitWidth.W64, Base.DECIMAL))
        assertEquals("1".repeat(64), ProgrammerMath.formatUnsigned(bits, BitWidth.W64, Base.BINARY))
    }

    @Test
    fun `formatting pads to the width except decimal and entry forms`() {
        assertEquals("00FF", ProgrammerMath.formatUnsigned(bi("255"), BitWidth.W16, Base.HEX))
        assertEquals("00000101", ProgrammerMath.formatUnsigned(bi("5"), BitWidth.W8, Base.BINARY))
        assertEquals("5", ProgrammerMath.formatUnsigned(bi("5"), BitWidth.W8, Base.DECIMAL))
        assertEquals("FF", ProgrammerMath.formatEntry(bi("255"), BitWidth.W8, Base.HEX))
        assertEquals("101", ProgrammerMath.formatEntry(bi("5"), BitWidth.W8, Base.BINARY))
    }

    @Test
    fun `bitwise identities at 8 bits`() {
        // 0xCC = 11001100, 0xAA = 10101010: AND = 10001000 = 0x88, OR = 11101110 = 0xEE, XOR = 01100110 = 0x66.
        assertEquals(bi("136"), ProgrammerMath.band(bi("204"), bi("170"), BitWidth.W8))
        assertEquals(bi("238"), ProgrammerMath.bor(bi("204"), bi("170"), BitWidth.W8))
        assertEquals(bi("102"), ProgrammerMath.bxor(bi("204"), bi("170"), BitWidth.W8))
        // NOT of 0xF0 within 8 bits flips every bit: 00001111 = 0x0F.
        assertEquals(bi("15"), ProgrammerMath.bnot(bi("240"), BitWidth.W8))
    }

    @Test
    fun `shifts move bits and then the width masks`() {
        // 1 << 7 puts the single bit on the 8-bit sign position: bits 128, signed -128.
        val shifted = ProgrammerMath.shl(bi("1"), 7, BitWidth.W8)
        assertEquals(bi("128"), shifted)
        assertEquals(bi("-128"), ProgrammerMath.signed(shifted, BitWidth.W8))
        // Arithmetic shift keeps the sign: 128 is -128 signed, >> 7 stays all-ones = bits 255 = -1.
        assertEquals(bi("255"), ProgrammerMath.shrArithmetic(bi("128"), 7, BitWidth.W8))
        assertEquals(bi("-1"), ProgrammerMath.signed(ProgrammerMath.shrArithmetic(bi("128"), 7, BitWidth.W8), BitWidth.W8))
        // Logical shift brings in zeros: 128 >> 7 = 1.
        assertEquals(bi("1"), ProgrammerMath.shrLogical(bi("128"), 7, BitWidth.W8))
    }

    @Test
    fun `a shift at or past the width saturates instead of wrapping around`() {
        assertEquals(bi("0"), ProgrammerMath.shl(bi("1"), 8, BitWidth.W8))
        assertEquals(bi("0"), ProgrammerMath.shrLogical(bi("128"), 8, BitWidth.W8))
        // Arithmetic past the width is all copies of the sign bit: negative stays 255, positive stays 0.
        assertEquals(bi("255"), ProgrammerMath.shrArithmetic(bi("128"), 8, BitWidth.W8))
        assertEquals(bi("0"), ProgrammerMath.shrArithmetic(bi("127"), 8, BitWidth.W8))
    }

    @Test
    fun `a negative shift is a caller error`() {
        assertThrows(IllegalArgumentException::class.java) { ProgrammerMath.shl(bi("1"), -1, BitWidth.W8) }
        assertThrows(IllegalArgumentException::class.java) { ProgrammerMath.shrLogical(bi("1"), -1, BitWidth.W8) }
        assertThrows(IllegalArgumentException::class.java) { ProgrammerMath.shrArithmetic(bi("1"), -1, BitWidth.W8) }
    }

    @Test
    fun `parse accepts a sign and digits legal in the base, then normalizes`() {
        assertEquals(bi("255"), ProgrammerMath.parse("-1", Base.DECIMAL, BitWidth.W8))
        assertEquals(bi("0"), ProgrammerMath.parse("256", Base.DECIMAL, BitWidth.W8))
        assertEquals(bi("255"), ProgrammerMath.parse("FF", Base.HEX, BitWidth.W8))
        assertEquals(bi("255"), ProgrammerMath.parse("ff", Base.HEX, BitWidth.W8))
        // -255 mod 256 = 1: the magnitude parses at any size and the width decides the bits.
        assertEquals(bi("1"), ProgrammerMath.parse("-FF", Base.HEX, BitWidth.W8))
    }

    @Test
    fun `parse refuses text that is not a number in the base`() {
        assertNull(ProgrammerMath.parse("", Base.DECIMAL, BitWidth.W8))
        assertNull(ProgrammerMath.parse("-", Base.DECIMAL, BitWidth.W8))
        assertNull(ProgrammerMath.parse("12A", Base.DECIMAL, BitWidth.W8))
        assertNull(ProgrammerMath.parse("8", Base.OCTAL, BitWidth.W8))
        assertNull(ProgrammerMath.parse("2", Base.BINARY, BitWidth.W8))
        assertNull(ProgrammerMath.parse("1.5", Base.DECIMAL, BitWidth.W8))
        assertNull(ProgrammerMath.parse("+1", Base.DECIMAL, BitWidth.W8))
    }

    @Test
    fun `parse and formatEntry round-trip in every base`() {
        for (base in Base.entries) {
            val parsed = ProgrammerMath.parse("101", base, BitWidth.W32) ?: continue
            val entry = ProgrammerMath.formatEntry(parsed, BitWidth.W32, base)
            assertEquals(parsed, ProgrammerMath.parse(entry, base, BitWidth.W32))
        }
        assertEquals(bi("5"), ProgrammerMath.parse(ProgrammerMath.formatEntry(bi("5"), BitWidth.W8, Base.BINARY), Base.BINARY, BitWidth.W8))
    }
}
