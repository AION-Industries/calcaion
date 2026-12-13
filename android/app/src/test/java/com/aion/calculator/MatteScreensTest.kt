package com.aion.calculator

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The matte preview revision, read off the screens' sources the same weaker way
 * [ScreenWiringTest] reads its contracts: the accent background shows on every
 * screen, history is ordinary matte cards, and geometry is a searchable card grid
 * with the shape drawn inside its card.
 */
class MatteScreensTest {

    private fun codeOf(relativePath: String): String {
        val file = File(File("src/main/java/com/aion/calculator"), relativePath)
        assertTrue("$relativePath missing", file.isFile)
        return Files.readAllLines(file.toPath())
            .filterNot { line ->
                val t = line.trimStart()
                t.startsWith("*") || t.startsWith("//") || t.startsWith("/*") || line.contains("//")
            }
            .joinToString("\n")
    }

    @Test
    fun `convert and geometry sit on the accent aurora like every other screen`() {
        assertTrue(codeOf("ui/ConvertScreen.kt").contains("AuroraBackground"))
        assertTrue(codeOf("ui/GeometryScreen.kt").contains("AuroraBackground"))
    }

    @Test
    fun `the programmer screen is matte, aurora-backed and sheet-driven`() {
        val programmer = codeOf("ui/ProgrammerScreen.kt")
        assertTrue("the programmer screen sits on the accent aurora", programmer.contains("AuroraBackground"))
        assertTrue("no glass surface on the programmer screen", !programmer.contains("GlassSurface("))
        assertTrue("no raw Color on the programmer screen", !programmer.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            programmer.contains("ProgrammerAction.FocusField"),
        )
        assertTrue(
            "the width caption states the wrap beside the selected width",
            programmer.contains("values wrap"),
        )
    }

    @Test
    fun `the number theory screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/NumberTheoryScreen.kt")
        assertTrue("the number theory screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the number theory screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the number theory screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("NumberTheoryAction.FocusField"),
        )
    }

    @Test
    fun `the date and time screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/DateTimeScreen.kt")
        assertTrue("the date and time screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the date and time screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the date and time screen", !screen.contains("Color("))
        assertTrue(
            "the Today chip sets the date through the core's action",
            screen.contains("setToday"),
        )
        assertTrue(
            "the working-days caption states the Sat/Sun weekend on screen (D-P4-6)",
            screen.contains("Working days to add (Sat/Sun skipped)"),
        )
    }

    @Test
    fun `the solver screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/SolverScreen.kt")
        assertTrue("the solver screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the solver screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the solver screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("SolverAction.FocusField"),
        )
    }

    @Test
    fun `the calculus screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/CalculusScreen.kt")
        assertTrue("the calculus screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the calculus screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the calculus screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("CalculusAction.FocusField"),
        )
        assertTrue(
            "the Taylor note states the numeric coefficients on screen",
            screen.contains("CALCULUS_TAYLOR_NOTE"),
        )
    }

    @Test
    fun `the financial screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/FinancialScreen.kt")
        assertTrue("the financial screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the financial screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the financial screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("FinancialAction.FocusField"),
        )
        assertTrue(
            "the conventions note states the loan rounding on screen (D-P5-4)",
            screen.contains("CONVENTIONS_NOTE"),
        )
    }

    @Test
    fun `the graphing screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/GraphingScreen.kt")
        assertTrue("the graphing screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the graphing screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the graphing screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("GraphingAction.FocusField"),
        )
        assertTrue(
            "the plot is drawn by the design-system library inside its matte card",
            screen.contains("CartesianPlot("),
        )
    }

    @Test
    fun `the statistics screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/StatisticsScreen.kt")
        assertTrue("the statistics screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the statistics screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the statistics screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("StatisticsAction.FocusField"),
        )
        assertTrue(
            "the percentile note states the Type-7 convention on screen (D-P6-3)",
            screen.contains("STATISTICS_PERCENTILE_NOTE"),
        )
    }

    @Test
    fun `the probability screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/ProbabilityScreen.kt")
        assertTrue("the probability screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the probability screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the probability screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("ProbabilityAction.FocusField"),
        )
        assertTrue(
            "the accuracy note states the numerical claim on screen (D-P6-4)",
            screen.contains("PROBABILITY_NUMERICAL_NOTE"),
        )
    }

    @Test
    fun `the discrete mathematics screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/DiscreteScreen.kt")
        assertTrue("the discrete mathematics screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the discrete mathematics screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the discrete mathematics screen", !screen.contains("Color("))
        assertTrue(
            "tapping a field focuses it, which is what aims the keypad sheet",
            screen.contains("DiscreteAction.FocusField"),
        )
        assertTrue(
            "the entered graph is drawn on a canvas in its matte card",
            screen.contains("Canvas("),
        )
    }

    @Test
    fun `the variables screen is matte, aurora-backed and sheet-driven`() {
        val screen = codeOf("ui/VariablesScreen.kt")
        assertTrue("the variables screen sits on the accent aurora", screen.contains("AuroraBackground"))
        assertTrue("no glass surface on the variables screen", !screen.contains("GlassSurface("))
        assertTrue("no raw Color on the variables screen", !screen.contains("Color("))
        assertTrue(
            "the value field is edited through the number-theory dispatch",
            screen.contains("numberTheoryActionFor"),
        )
        assertTrue(
            "the layout names no raw dimensions beyond the touch floor",
            screen.contains("48.dp"),
        )
    }

    @Test
    fun `no screen paints the full-cover matte sheet over the aurora`() {
        for (path in listOf("ui/MoreScreen.kt", "ui/MatrixScreen.kt", "ui/SettingsScreen.kt")) {
            assertTrue(
                "$path must not cover the accent background with bgMatte",
                !codeOf(path).contains(".background(AionTheme.colors.bgMatte)"),
            )
        }
    }

    @Test
    fun `history rows are ordinary cards with single-line ellipsis text, not glass`() {
        val history = codeOf("ui/HistoryScreen.kt")
        assertTrue(!history.contains("GlassSurface("))
        assertTrue(history.contains("maxLines = 1"))
        assertTrue(history.contains("TextOverflow.Ellipsis"))
    }

    @Test
    fun `the fifth tab is named More and the hub carries no history list any more`() {
        val tabBar = codeOf("ui/TabBar.kt")
        assertTrue("the tab is labelled More", tabBar.contains("\"More\""))
        assertTrue("the old Settings label is gone from the bar", !tabBar.contains("\"Settings\""))
        val more = codeOf("ui/MoreScreen.kt")
        assertTrue("the hub's title is More, like its tab", more.contains("MORE_TITLE = \"More\""))
        assertTrue("history no longer lives inside the hub", !more.contains("mergeHistory("))
    }

    @Test
    fun `the calculator's history button opens the history page`() {
        val activity = codeOf("MainActivity.kt")
        assertTrue(activity.contains("composable(Route.HISTORY)"))
        assertTrue(activity.contains("HistoryScreen("))
        assertTrue(
            "HISTORY opens the page rather than switching tabs",
            activity.contains("navigate(Route.HISTORY)"),
        )
    }

    @Test
    fun `the matrix result display sits at the top and a cell tap opens the keypad sheet`() {
        val matrix = codeOf("ui/MatrixScreen.kt")
        val display = matrix.indexOf("MatrixResultDisplay(")
        val grid = matrix.indexOf("MatrixEditorGrid(")
        assertTrue("the result display is composed", display >= 0)
        assertTrue("and it sits above the editor grid", display < grid)
        assertTrue("tapping a cell opens the numeric sheet", matrix.contains("ConverterKeypadSheet("))
        assertTrue("and the sheet reports into the tab-bar hiding", matrix.contains("onNumericSheetVisibilityChanged(keypadOpen)"))
        assertTrue("and is dismissed by Done through onDismiss", matrix.contains("onDismiss = { keypadOpen = false }"))
    }

    @Test
    fun `the geometry search field is a taller touch target than one text line`() {
        val geo = codeOf("ui/GeometryScreen.kt")
        assertTrue(geo.contains("GEOMETRY_SEARCH_HEIGHT"))
        assertTrue(geo.contains("heightIn(min = GEOMETRY_SEARCH_HEIGHT)"))
    }

    @Test
    fun `the matrix size segmented control is gone and the output display is bigger`() {
        val matrix = codeOf("ui/MatrixScreen.kt")
        assertTrue("no 2x2 3x3 4x4 segmented control remains", !matrix.contains("MatrixSizeSwitch("))
        assertTrue("the result display opens above the old result step", matrix.contains("72.sp"))
        assertTrue(
            "the result display carries real vertical room",
            matrix.contains(".padding(horizontal = AionSpacing.sectionGap, vertical = AionSpacing.sectionGap)"),
        )
    }

    @Test
    fun `page titles are drawn in the larger page-title face, clear of the status bar`() {
        val header = codeOf("ui/ScreenHeader.kt")
        assertTrue("the title uses the pageTitle style", header.contains("AionTypeScale.pageTitle"))
        assertTrue("and its typography", header.contains("typography.pageTitle"))
        assertTrue(
            "and the header pads its top so the title sits below the phone's top panel",
            header.contains(".padding(top = AionSpacing.sectionGap / 2)"),
        )
    }

    @Test
    fun `convert picks a unit from every category now that the capsule row is gone`() {
        val convert = codeOf("ui/ConvertScreen.kt")
        assertTrue("the unit picker groups units under their categories", convert.contains("asUnitGroups"))
        assertTrue("no category capsules are composed", !convert.contains("onSelectCategory"))
    }

    @Test
    fun `the unit sheet opens on categories alone and reveals units under the tapped one`() {
        val sheets = java.io.File(
            java.io.File("..", "core/designsystem/src/main/kotlin/com/aion/calculator/designsystem"),
            "components/ConverterSheets.kt",
        )
        assertTrue("ConverterSheets.kt missing", sheets.isFile)
        val code = java.nio.file.Files.readAllLines(sheets.toPath())
            .filterNot { line -> line.trimStart().startsWith("//") || line.trimStart().startsWith("*") }
            .joinToString("\n")
        assertTrue("units are passed as groups, not one flat list", code.contains("groups: List<PickerGroup>"))
        assertTrue("a group header row exists for the categories", code.contains("PickerGroupRow("))
        assertTrue("the units draw only while their group stands open", code.contains("pickerExpandedGroupIds("))
        assertTrue("the collapsed state is the default, so nothing opens with the sheet", code.contains("mutableStateOf(emptySet<String>())"))
    }

    @Test
    fun `matrix operation buttons never wrap onto a second line`() {
        assertTrue(codeOf("ui/MatrixScreen.kt").contains("maxLines = 1"))
    }

    @Test
    fun `geometry is a searchable two-column card grid with the shape drawn in its card`() {
        val geo = codeOf("ui/GeometryScreen.kt")
        assertTrue(geo.contains("LazyVerticalGrid"))
        assertTrue(geo.contains("geometryQuery"))
        assertTrue(geo.contains("Canvas("))
    }

    @Test
    fun `the about section states who made the app, its credit and how to check for updates`() {
        val about = codeOf("ui/AboutSection.kt")
        assertTrue("the section is headed About", about.contains("About"))
        assertTrue(
            "the description opens by naming the app and its maker",
            about.contains("Calcaion is a calculator and mathematical toolkit by Aion Technologies"),
        )
        assertTrue("the maker is credited by name", about.contains("Made by Aion Technologies"))
        assertTrue("the copyright line is drawn", about.contains("© 2026 Aion Technologies"))
        assertTrue("the manual check is offered by name", about.contains("Check for updates"))
        assertTrue(
            "a completed manual check with nothing newer answers in words",
            about.contains("You are up to date."),
        )
        assertTrue(
            "the section is one matte card on the raised fill, the HistoryRowItem recipe",
            about.contains("bgRaised") &&
                about.contains("RoundedCornerShape(AionShapes.key)") &&
                about.contains("bgMatteHairline"),
        )
        assertTrue(
            "the GitHub row names the org, its handle and the browser it opens, and swallows a missing browser",
            about.contains("Aion Technologies") &&
                about.contains("AION-Industries") &&
                about.contains("ActivityNotFoundException"),
        )
        // Read raw, not through codeOf: codeOf drops any line containing "//", and the
        // org URL's own line carries one — the needle would be filtered before it was sought.
        val aboutRaw = Files.readAllLines(
            File(File("src/main/java/com/aion/calculator"), "ui/AboutSection.kt").toPath(),
        ).joinToString("\n")
        assertTrue(
            "the GitHub row opens the org page",
            aboutRaw.contains("https://github.com/AION-Industries"),
        )
        assertTrue(
            "the check action is borderless now: no pill, and the accent survives only as the enabled text ink",
            !about.contains("AionShapes.pill") &&
                about.contains("colors.accentPrimary") &&
                !about.contains("background(if (checkEnabled)"),
        )
    }
}
