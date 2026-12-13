package com.aion.calculator.designsystem.theme

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * Every string this app draws, in the one face it is drawn in.
 *
 * ## Why this function still exists with one family behind it
 *
 * **It emits a single run in a single family, and that is the whole of what is left to do — but it is
 * not nothing.** The project's rule is that **every `Text` in this app is handed a string from this
 * function**, and `TextFaceWiringTest` in `:app` reads all seventeen `Text(` call sites in that module
 * to hold it. **A bare `String` at a call site is a string whose face is whatever the style happens to
 * ask for**, which was invisible for two phases because there were two families and the fallback hid it;
 * with one family it is still invisible, and the rule is what keeps the face a decision in one place
 * rather than something that arrives per style.
 *
 * **So the indirection is kept deliberately and the coverage machinery under it is deleted.**
 * `SPACEGOME_COVERAGE`, `SPACEGOME_RANGES`, `drawsInDisplay` and `fallbackCodePoints` existed for one
 * purpose: to decide, per run, which of two faces could draw which character. **There is one face and
 * it can draw everything this app draws** — `AionGlyphFontTest` asserts that against the TTF's own
 * `cmap`, and it is a claim about Inter rather than about a split.
 *
 * ## Why the deletion is a *simplification* and not a loss, which is the thing worth recording
 *
 * **This file's previous state carried a 210-entry coverage table and a per-code-point segmentation
 * walk, and both existed because of a real Compose constraint:** a
 * [androidx.compose.ui.text.font.FontFamily] is matched by weight and never by glyph, so a family
 * cannot fall back for a single missing character and the segmentation was the only way to draw a line
 * containing `π` in two faces. **The reason that is gone is that the narrow face was deleted rather than
 * promoted:**
 *
 * - **Space-Gome mapped 210 code points; all three Inter files map 2,852.**
 * - **Space-Gome was missing `( ) < > [ ] { | }`** — nine characters, and nine of the characters this
 *   project draws most, since both grouping brackets are keys and `|` is the absolute-value key's
 *   caption. **No Inter file is missing any ASCII character.**
 *
 * **Inter therefore strictly dominates the face it replaced, on coverage.** A future session wondering
 * what was lost should read that: nothing was lost, the ASCII gaps closed, and the coverage went up by
 * a factor of thirteen. See `AionTypography`'s KDoc for the same measurement and for what it cost the
 * *other* way round, which was width rather than coverage and which was also an improvement.
 *
 * ## What it still cannot promise
 *
 * **A character Inter does not cover still draws a box.** No arrangement of one family or two fixes
 * that; it needs a third font. **This module cannot enumerate the strings that could carry one** — the
 * history timestamp is composed by `DateTimeFormatter.ofLocalizedDateTime(MEDIUM, SHORT)` in the
 * device's locale, so it is the one string drawn here that is not a literal — and the assertion that
 * covers what *can* be enumerated is `AionGlyphFontTest`, which reports the code point rather than
 * editing the string to make itself pass.
 *
 * ## The run structure survives, and that is not sentiment
 *
 * **One `SpanStyle` over one run rather than a bare [AnnotatedString], even though with one family they
 * draw identically.** The mechanism that made two faces possible is a per-run `SpanStyle.fontFamily` on
 * an `AnnotatedString` — `MultiParagraph` resolves a family per styled run — **and it is the only place
 * a second family could ever go.** Emitting the run means the arrangement is still there for a future
 * face rather than having to be rebuilt, and it keeps the drawn thing identical to what it was.
 *
 * **Not a `@Composable`, and that is deliberate.** Every call site reads `AionTheme.typography` and hands
 * it in, so the theme this text is drawn in is visible at the site rather than hidden inside a helper —
 * and a plain function is one a JVM suite can call, which is the only way the emission itself is
 * test-covered at all.
 *
 * **The empty string is the empty annotated string**, and a string drawn in a style that opted out of
 * this function comes back as a plain [AnnotatedString] with no spans — **which is what
 * [AionTypeScale.Style.throughDisplayText] is for** and what `AionTypeScaleTest` holds every style to.
 *
 * @param style the type-scale entry, and **the only thing that varies**: it decides whether the string
 *   goes through this function at all. A JVM test can call this; nothing here can read a `TextStyle`.
 */
fun AionTypography.displayText(text: String, style: AionTypeScale.Style): AnnotatedString =
    if (!style.throughDisplayText) {
        AnnotatedString(text)
    } else {
        buildAnnotatedString {
            pushStyle(SpanStyle(fontFamily = family))
            append(text)
            pop()
        }
    }