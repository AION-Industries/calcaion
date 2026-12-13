package com.aion.calculator.designsystem

import java.io.File
import java.nio.file.Files

/**
 * The bundled font files and the TrueType reader that answers questions about them, in one file
 * because **that reader is a responsibility of its own and not a part of any assertion.**
 *
 * **It was inlined in `AionGlyphFontTest` for its first three tasks and came out when the second face
 * arrived**: that file crossed the 500-line cap, and the split is by responsibility rather than by line
 * count, which is the reason the cap moved from 300 to 500 in the first place. **What this file holds is
 * "how do I ask a font a question"; what stayed behind is "which questions are asked and what the
 * answers have to be".** The assertions are the part that decides whether a caption renders, and a
 * reader of `cmap` bytes is not that.
 *
 * **There are three files rather than four, and that is the whole of what the font change cost or saved
 * here.** The fourth was Space-Gome, and with it went every question this reader could only answer by
 * comparing two faces: which of them covers a character, which printable ASCII the narrow one cannot
 * draw, and which key captions the narrow one cannot hold. **A reader that answered three questions is
 * kept because it answers one — "does Inter have this" — and the one it cannot be asked any more is
 * recorded in `AionTypography`'s KDoc rather than re-derived here.**
 *
 * **Nothing here knows what a caption is.** [FontFile] names three files and [AionFont] answers "which
 * code points does this one cover", "how wide is this string at this size" and "does it have a weight
 * axis" — all three of which are questions about the file and not about the design, and all three of
 * which are the reason a module with `junit` and no `ui-test` can say anything about glyph coverage at
 * all.
 */

/** The bundled font files, located from the test's own class file. */
internal enum class FontFile(val fileName: String) {
    InterLight("inter_light.ttf"),
    InterRegular("inter_regular.ttf"),
    InterMedium("inter_medium.ttf"),
}

/** Every bundled file, which is now all of them and one family. */
internal val InterFont: List<FontFile> = FontFile.entries.toList()

/**
 * One TrueType file, read as far as four of its tables.
 *
 * **Only `head`, `hmtx`, `cmap` and the table directory are read, because only those questions are
 * asked.** A complete shaper is not needed for "is there a glyph for this character", "how wide is it"
 * or "does this file have a weight axis", and building one would be a project of its own. **Format 4 of
 * `cmap` is the only subtable format parsed**, which is the format every desktop and Android font
 * carries and the one these four files use; **a format-12-only font would be reported as covering
 * nothing**, and the failure message would name the file, because a wrong answer in the safe direction
 * here is a build that stops rather than a device with a tofu box.
 *
 * **Big-endian reads throughout, because that is what a font file is**, and `unitsPerEm` is read from
 * `head` rather than assumed to be 1000 or 2048 — which is the assumption that would make every width
 * in this file wrong by a factor of two, and the two faces here differ in it.
 */
internal class AionFont(private val name: String, private val bytes: ByteArray) {

    /** Every table this file's directory holds, which is how "does it have a weight axis" is asked. */
    fun tables(): Set<String> {
        val held = linkedSetOf<String>()
        for (index in 0 until u16(0, 4)) {
            val record = 12 + index * 16
            held += String(bytes, record, 4, Charsets.ISO_8859_1)
        }
        return held
    }

    /** This file's `head.unitsPerEm`, which every width below is measured against. */
    fun unitsPerEm(): Int = u16(table("head"), UNITS_PER_EM)

    /** The code points this file's `cmap` maps to a real glyph, glyph zero excluded. */
    fun codepoints(): Set<Int> {
        val cmap = table("cmap")
        var covered = emptySet<Int>()
        for (index in 0 until u16(cmap, 2)) {
            val offset = u32(cmap, 4 + index * 8 + 4)
            if (u16(cmap, offset) == FORMAT_4) covered += format4(cmap, offset)
        }
        return covered
    }

    /** [text] at [sizeSp], in density-independent pixels, from `hmtx` against `head`. */
    fun advanceWidthDp(text: String, sizeSp: Float): Float {
        val metricCount = u16(table("hhea"), NUMBER_OF_H_METRICS)
        val hmtx = table("hmtx")
        return text.sumOf { character ->
            val index = minOf(glyphFor(character.code), metricCount - 1)
            u16(hmtx, index * 4).toDouble()
        }.toFloat() / unitsPerEm() * sizeSp
    }

    private fun glyphFor(codePoint: Int): Int {
        val cmap = table("cmap")
        for (index in 0 until u16(cmap, 2)) {
            val offset = u32(cmap, 4 + index * 8 + 4)
            if (u16(cmap, offset) != FORMAT_4) continue
            val segment = segmentOf(cmap, offset, codePoint) ?: continue
            val delta = deltaOf(cmap, offset, segment)
            val range = u16(cmap, rangesAt(cmap, offset) + segment * 2)
            val start = u16(cmap, startsAt(cmap, offset) + segment * 2)
            return if (range == 0) {
                (codePoint + delta) and 0xFFFF
            } else {
                val at = rangesAt(cmap, offset) + segment * 2 + range + (codePoint - start) * 2
                val glyph = u16(cmap, at)
                if (glyph == 0) 0 else (glyph + delta) and 0xFFFF
            }
        }
        return 0
    }

    /** The code points `cmap`'s format-4 subtable at [offset] maps, glyph zero excluded. */
    private fun format4(cmap: Int, offset: Int): Set<Int> {
        val segments = u16(cmap, offset + 6) / 2
        val covered = HashSet<Int>()
        for (segment in 0 until segments) {
            val first = u16(cmap, startsAt(cmap, offset) + segment * 2)
            val last = u16(cmap, endsAt(cmap, offset) + segment * 2)
            val delta = deltaOf(cmap, offset, segment)
            val range = u16(cmap, rangesAt(cmap, offset) + segment * 2)
            for (code in first..last) {
                if (code == 0xFFFF) continue
                val glyph = if (range == 0) {
                    (code + delta) and 0xFFFF
                } else {
                    val at = rangesAt(cmap, offset) + segment * 2 + range + (code - first) * 2
                    val value = u16(cmap, at)
                    if (value == 0) 0 else (value + delta) and 0xFFFF
                }
                if (glyph != 0) covered += code
            }
        }
        return covered
    }

    /** The segment containing [codePoint], or `null` when no segment does. */
    private fun segmentOf(cmap: Int, offset: Int, codePoint: Int): Int? {
        val segments = u16(cmap, offset + 6) / 2
        for (segment in 0 until segments) {
            val first = u16(cmap, startsAt(cmap, offset) + segment * 2)
            val last = u16(cmap, endsAt(cmap, offset) + segment * 2)
            if (codePoint in first..last) return segment
        }
        return null
    }

    private fun deltaOf(cmap: Int, offset: Int, segment: Int): Int =
        u16(cmap, startsAt(cmap, offset) + u16(cmap, offset + 6) + segment * 2).toShort().toInt()

    private fun endsAt(cmap: Int, offset: Int): Int = offset + 14

    private fun startsAt(cmap: Int, offset: Int): Int = endsAt(cmap, offset) + u16(cmap, offset + 6) + 2

    /**
     * Where `idRangeOffset` begins, which is **two** `segCount`-long arrays past [startsAt] and not
     * one.
     *
     * **This was wrong until the second font arrived, and the reason is worth more than the fix.** A
     * format-4 subtable lays its four arrays out back to back after the header: `endCode`, `startCode`,
     * `idDelta` and `idRangeOffset`, each `segCount` entries of two bytes. **The reader this file
     * replaced added `segCount * 2` once, so `idRangeOffset` was read out of `idDelta`** — and every
     * glyph in a segment whose `idRangeOffset` is non-zero was resolved from the wrong bytes.
     *
     * **Three Inter weights hid it.** Inter's three `cmap`s have 86 of 241 segments with a non-zero
     * `idRangeOffset`, so the coverage sets were wrong — **but the bytes read at the wrong pointer were
     * small, so nothing ever read out of bounds and the suite stayed green.** Space-Gome has 6 of 38
     * such segments and 32 of its 38 `idDelta` entries non-zero, so the wrong pointer produced an
     * `idRangeOffset` of tens of thousands and the reader walked off the end of a 34KB file.
     *
     * **So "U+0192 is in all three Inter `cmap`s" was a claim about a partly wrong parser**, and the
     * character the file was written to answer a question about was one of the affected ones. The
     * assertion is unchanged and now means what it says.
     */
    private fun rangesAt(cmap: Int, offset: Int): Int =
        startsAt(cmap, offset) + 2 * u16(cmap, offset + 6)

    /** The offset of the table named [tag], or a failure naming what the file does carry. */
    private fun table(tag: String): Int {
        val numTables = u16(0, 4)
        for (index in 0 until numTables) {
            val record = 12 + index * 16
            if (String(bytes, record, 4, Charsets.ISO_8859_1) == tag) return u32(0, record + 8)
        }
        throw AssertionError(
            "$name has no '$tag' table among its $numTables, so this reader cannot answer its question " +
                "and must fail rather than answer it wrongly",
        )
    }

    private fun u16(at: Int, offset: Int): Int =
        ((bytes[offset + at].toInt() and 0xFF) shl 8) or (bytes[offset + at + 1].toInt() and 0xFF)

    private fun u32(at: Int, offset: Int): Int =
        ((bytes[offset + at].toInt() and 0xFF) shl 24) or
            ((bytes[offset + at + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + at + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + at + 3].toInt() and 0xFF)

    companion object {
        private const val FORMAT_4 = 4
        private const val UNITS_PER_EM = 18
        private const val NUMBER_OF_H_METRICS = 34

        /**
         * The four files, read once for the whole suite run.
         *
         * **`lazy` rather than a `remember`, because this is a plain JUnit test with no Compose
         * runtime.** Four files are parsed per run and each parse is a few thousand iterations, so
         * there is nothing to win and a mutable field would be a second source of truth about what was
         * read.
         *
         * **Every file is located and read at construction, not on first use.** A missing font must
         * fail the suite rather than fail whichever test happened to reach it first, and
         * [assertTrue] on an empty set — the vacuity this project names more than once — is not a
         * substitute for "the file is there".
         */
        private val fonts: Map<FontFile, AionFont> by lazy {
            FontFile.entries.associateWith { font ->
                AionFont(font.fileName, Files.readAllBytes(font.file().toPath()))
            }
        }

        /** The reader for [font]. */
        fun at(font: FontFile): AionFont = fonts.getValue(font)
    }
}

/** Where [this] font's file is, found by walking up from this file's own class. */
internal fun FontFile.file(): File {
    val starts = listOfNotNull(
        File(System.getProperty("user.dir").orEmpty()).absoluteFile,
        AionGlyphFontTest::class.java.protectionDomain?.codeSource?.location
            ?.let { File(it.toURI()) }?.takeIf { it.isDirectory },
    )
    val directory = starts.asSequence()
        .flatMap { start -> generateSequence(start) { it.parentFile } }
        .map { File(it, "src/main/res/font") }
        .firstOrNull { it.isDirectory && File(it, fileName).isFile }
    ?: throw AssertionError(
        "no src/main/res/font/$fileName above ${starts.joinToString { it.path }} — the font this module " +
            "draws every caption in could not be found, and every assertion about glyph coverage would " +
            "pass vacuously",
    )
    return File(directory, fileName)
}
