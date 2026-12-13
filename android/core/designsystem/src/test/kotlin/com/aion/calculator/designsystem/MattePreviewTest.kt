package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.scientificChips
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.glass.glowsFor
import com.aion.calculator.designsystem.glass.sheensFor
import com.aion.calculator.designsystem.token.AionPalette
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.ui.unit.dp
import org.junit.Test

/**
 * The matte preview revision: no glass anywhere, the accent colour visible in the
 * background on every screen, round calculator keys, no empty band under the keypad,
 * and the preview's chip strip — asserted as values where a JVM test can reach them
 * and as source needles where it cannot (this module has no ui-test).
 */
class MattePreviewTest {

    @Test
    fun `no tier blurs its backdrop or glows, and no surface sheens`() {
        for (style in GlassStyle.entries) {
            assertFalse("$style must not blur (matte revision)", style.blursBackdrop)
            assertFalse("$style must not glow (matte revision)", style.glows)
            assertFalse("$style must not sheen (matte revision)", sheensFor(style))
            assertFalse("$style must not glow even when asked (matte revision)", glowsFor(style, glowRemoved = false))
        }
    }

    @Test
    fun `the accent is visible in the background, at preview strength, in both themes`() {
        for (colors in listOf(AionPalette.dark, AionPalette.light)) {
            assertTrue("violet alpha ${colors.auroraVioletAlpha}", colors.auroraVioletAlpha >= 0.40f)
            assertTrue("blue alpha ${colors.auroraBlueAlpha}", colors.auroraBlueAlpha >= 0.32f)
            assertEquals("light/dark raised surfaces are opaque matte", 1f, colors.bgRaised.alpha, 0.0001f)
        }
    }

    @Test
    fun `the aurora blobs sit where the preview puts them - accent top-right, equals bottom-left`() {
        val code = SourceCode.codeOf(SourceCode.named("AuroraBlobs.kt"))
        assertTrue(code.contains("Offset(0.88f, 0.12f)"))
        assertTrue(code.contains("Offset(0.08f, 0.88f)"))
    }

    @Test
    fun `the backdrop blur is gone - no haze sampling and no haze source`() {
        val code = SourceCode.codeOf(SourceCode.named("AuroraBackground.kt"))
        assertFalse(code.contains("hazeBlur"))
        assertFalse(code.contains("hazeSource"))
    }

    @Test
    fun `the translucent tier paints the opaque raised fill, and panels draw no sheen`() {
        val code = SourceCode.codeOf(SourceCode.named("GlassSurface.kt"))
        assertTrue(code.contains("GlassStyle.TRANSLUCENT -> colors.bgRaised"))
        assertFalse(code.contains("aionSheen(accent)"))
    }

    @Test
    fun `the display is not a glass panel`() {
        val code = SourceCode.codeOf(SourceCode.named("CalculatorDisplay.kt"))
        assertFalse(code.contains("GlassSurface("))
    }

    @Test
    fun `the calculator takes no bottom inset and no bottom clearance above the tab bar`() {
        val code = SourceCode.codeOf(SourceCode.named("CalculatorLayoutSample.kt"))
        assertTrue(code.contains("WindowInsetsSides.Top + WindowInsetsSides.Horizontal"))
        assertFalse(code.contains(".padding(bottom = AionSpacing.sectionGap)"))
    }

    @Test
    fun `single-column calculator keys are drawn as circles`() {
        val code = SourceCode.codeOf(SourceCode.named("KeySpec.kt"))
        assertTrue(code.contains("aspectRatio(1f)"))
    }

    @Test
    fun `the chip strip is brackets, sin cos tan, ln log, root, square, pi, e`() {
        assertEquals(
            listOf("(", ")", "sin", "cos", "tan", "ln", "log", "√", "x²", "π", "e"),
            scientificChips().map { it.label },
        )
        val code = SourceCode.codeOf(SourceCode.named("ScientificChipStrip.kt"))
        assertTrue("chips scroll horizontally at intrinsic width", code.contains("horizontalScroll"))
        assertFalse("the angle toggle lives in the display action row, not the strip", code.contains("AngleMode"))
        assertFalse("the functions toggle lives in the display action row, not the strip", code.contains("ToggleFunctions"))
    }

    @Test
    fun `convert matches the preview - heroes first, then the unit list in one card, no chip capsules`() {
        val code = SourceCode.codeOf(SourceCode.named("ConverterLayoutSample.kt"))
        val heroes = code.indexOf("SwapHeroes(")
        val list = code.indexOf("LazyColumn(")
        assertTrue("the heroes are drawn first", heroes >= 0)
        assertTrue("the unit list sits below the heroes", list > heroes)
        assertFalse("the category capsule row below the fields is gone", code.contains("ConverterCategoryChips("))
        assertFalse("no horizontally scrolling capsule row remains in the layout", code.contains("LazyRow"))
        assertTrue("the unit list is grouped in one opaque flat card", code.contains("FlatSurface("))
        assertTrue("the list card takes the height the capsules gave up", code.contains("weight(1f)"))
    }

    @Test
    fun `each converter hero carries its From or To caption and a unit pill`() {
        val hero = SourceCode.codeOf(SourceCode.named("ConverterHero.kt"))
        assertTrue("the hero takes a caption", hero.contains("caption: String"))
        assertTrue("the unit identity is drawn as a pill", hero.contains("AionShapes.pill"))
        val layout = SourceCode.codeOf(SourceCode.named("ConverterLayoutSample.kt"))
        assertTrue("the source hero is captioned From", layout.contains("\"From\""))
        assertTrue("the target hero is captioned To", layout.contains("\"To\""))
    }

    @Test
    fun `calculator keys grew again - taller floor and ceiling, narrower screen edge, same tight gaps`() {
        assertEquals(72.dp, AionSpacing.keyHeight)
        assertEquals(112.dp, AionSpacing.keyHeightMax)
        assertEquals(6.dp, AionSpacing.keyGap)
        assertEquals("the screen edge gives its width to the keys", 10.dp, AionSpacing.screenH)
    }

    @Test
    fun `a pressed calculator key colours its own face, with no shadow halo around it`() {
        val code = SourceCode.codeOf(SourceCode.named("CalculatorKey.kt"))
        assertFalse("no elevation shadow may ring the key", code.contains(".shadow("))
        assertTrue("the press still tints the key's own fill", code.contains("pressFillFor(face.top"))
    }

    @Test
    fun `matrix cells are a modest fixed square and every cell text uses the one tabular style`() {
        val code = SourceCode.codeOf(SourceCode.named("MatrixEditorPanel.kt"))
        assertTrue("cells are the named fixed size, not a full-width stretch", code.contains("MATRIX_CELL_SIZE"))
        assertTrue("the fixed size is the modest 64dp square", code.contains("64.dp"))
        assertFalse("cells no longer fill the row width by weight", code.contains("weight(1f)"))
        assertTrue("every cell draws in the tabular expression style", code.contains("AionTypeScale.expression"))
    }

    @Test
    fun `the converter hero pads its caption clear of the rounded card corner`() {
        val hero = SourceCode.codeOf(SourceCode.named("ConverterHero.kt"))
        assertTrue(
            "the caption and pill sit inside the preview's hero padding, not flush on the clip",
            hero.contains(".padding(horizontal = AionSpacing.sectionGap, vertical = AionSpacing.keyGap)"),
        )
    }

    @Test
    fun `the converter unit rows are taller than the bare touch floor`() {
        val row = SourceCode.codeOf(SourceCode.named("ConversionUnitRow.kt"))
        assertTrue("rows carry the named taller height", row.contains("UNIT_ROW_HEIGHT"))
    }

    @Test
    fun `the converter hero's ladder opens one step lower again`() {
        assertEquals(
            "the hero figure opens at 40sp, not the calculator result's 56sp or the old hero 48sp",
            40f,
            AionTypeScale.converterHeroSteps.first().sizeSp,
            0.0001f,
        )
    }

    @Test
    fun `the converter keypad sheet ends in a Done key`() {
        val code = SourceCode.codeOf(SourceCode.named("ConverterKeypad.kt"))
        assertTrue(code.contains("\"Done\""))
    }
}
