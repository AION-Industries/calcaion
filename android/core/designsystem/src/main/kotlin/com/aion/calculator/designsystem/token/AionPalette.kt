package com.aion.calculator.designsystem.token

import androidx.compose.ui.graphics.Color
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.ThemeMode

/**
 * The colour tokens.
 *
 * Plain [Color] constants, not a `@Composable` accessor, so that a JVM test can read a number and
 * check it. That is not stylistic: spec §4.1 requires the contrast ratios to be asserted by a unit
 * test, and `Color` is an inline value class over `ULong` with no Android dependency at all.
 *
 * Four values here differ from the phase-1 spec §4.1. Spec §5.4 records, for each, the ratio that
 * failed its requirement and the ratio after the correction; `AionPaletteTest` reproduces the four
 * corrected figures — 7.85:1, 4.94:1, 7.88:1, 5.26:1 — three of them on the composited SOLID key
 * face, and the fourth on `bg.base`. Do not "restore" them from the phase-1 spec: the phase-1
 * spec's own contrast test is the authority, and these are the values that pass it.
 */
object AionPalette {

    val dark = AionColors(
        bgBase = Color(0xFF090910),
        bgRaised = Color(0xFF0F0F18),
        // `bg.raised` at the ruled 94% — see `bgMatte`'s KDoc for the band and for why the two ends of
        // it are the user's requirement. Spelled out here rather than derived from the line above,
        // because `bgRaised` is a constructor argument and not a value this object can read;
        // `AionPaletteTest` holds the derivation instead.
        bgMatte = Color(0xFF0F0F18).copy(alpha = 0.94f),
        // **The scrim is this one, and it is the only colour in this object that is *darker* than the
        // backdrop it is laid over.** Below `#000000` there is nowhere left to go in this theme, which is
        // why the figure is pure black rather than another near-black. **The 48% is the alpha this entry
        // replaced — `bgMatteScrimAlpha`, and its `bgMatteScrimFill` — and it was not re-derived when the
        // pair moved here.** Read [bgScrim]'s KDoc for the `a / (1 + a)` solve the figure comes from, for
        // the two separations it balances, and for what one-keypad Task 6 deleted and why.
        bgScrim = Color(0xFF000000).copy(alpha = 0.48f),
        // **The matte hairline is white here and near-black in the light theme, and the reason is the
        // one every other pair in this object already gives: two surfaces with opposite luminance, so
        // one colour cannot draw a legible edge on both.** 9% is [GlassSurface]'s own border figure
        // rather than a number chosen here — a hairline is not an edge, and it is the one place this
        // palette and the glass package agree on purpose.
        bgMatteHairline = Color(0xFFFFFFFF).copy(alpha = 0.09f),
        // **The base palettes are the Volt duo, spelled out — `colorsFor(DARK, VOLT)` below resolves to
        // exactly this.** The accent was `#8B7CFF`, then the user's `#FF7420` for the converter's whole
        // life; the iOS redesign replaced the single orange accent with the four duos of `AccentDuo`,
        // and Volt — the user's `#3A00FF` / `#FF4A1C` from that brief — is the default the base palettes
        // publish. See [accentPrimary]'s KDoc for what the orange interim was and why it has ended.
        accentPrimary = Color(0xFF3A00FF),
        // **Colour 2, the `=` key's fill and nothing else.** Operators take `accentPrimary`; this takes
        // the equals key alone, so the two can never be confused for one another on the keypad.
        accentEquals = Color(0xFFFF4A1C),
        // **Colour 1 one step deeper — the accent scaled to 80% of itself, which preserves the hue
        // exactly.** `AionPaletteTest` holds that both themes' two accents share one hue, which is the
        // relationship a reader cannot re-derive from two hexes.
        accentSecondary = Color(0xFF2E00CC),
        // **Colour 1 as ink: `#3A00FF` itself measures 2.05:1 on the flat fill, so dark Volt's text
        // variant is lightened toward white until it clears 4.5:1.** See `AccentDuo`'s KDoc for the
        // derivation and which duo values needed it.
        accentText = Color(0xFF9B7DFF),
        // White on either accent fill, in both themes: every duo's colour 1 and colour 2 is a
        // saturated mid-dark hue whose white glyph `AionPaletteTest` already measures, so the
        // ink that sits on an accent fill is this token rather than a literal at a call site.
        textOnAccent = Color.White,
        // **The accent's own colour at 14%, and it is the *selected unit row's* fill.** It exists as a
        // token rather than as a `Color.copy` at a call site for the rule every other colour in this file
        // follows — a composable that reached for `accentPrimary.copy(alpha = 0.14f)` would carry an alpha
        // nothing could fail on, and two components would each hold their own. See [accentWash] on the data
        // class for the 14% and the reason the selected row is a wash and not a border.
        accentWash = Color(0xFF3A00FF).copy(alpha = 0.14f),
        // **The wordmark gradient's two stops, Volt's dark pair.** See [brandA] on the data class.
        brandA = Color(0xFF7A52FF),
        brandB = Color(0xFF2B00E0),
        // **The flat family, and it is three values rather than one because a flat surface is made of a
        // fill, an edge and a separator and each of the three has to be a decision somebody made.** See
        // [bgFlatFill], [bgFlatHairline] and [bgFlatRule] on the data class for why they are 9%, 14% and
        // 5.5%, and for the one screen that reads them.
        // Matte revision: the flat fill is opaque bg.raised, not ink at 9% — over the accent
        // aurora a translucent fill reads as glass again, which is the look being removed.
        bgFlatFill = Color(0xFF0F0F18),
        bgFlatHairline = Color(0xFFFFFFFF).copy(alpha = 0.14f),
        bgFlatRule = Color(0xFFFFFFFF).copy(alpha = 0.055f),
        // The user-chosen press colour, and the only colour in this palette that was picked by eye
        // rather than derived. It is a **darker** blue than `accentPrimary` was (#8B7CFF; the accent is
        // now #FF7420 and no longer in this family at all), which matters for the tint amount: a press
        // is a lerp *toward* this, so a darker target travels less luminance for the same fraction. At the
        // original 12% it moved `bg.raised` only to #12142C, a weaker response than the violet's #1E1C34,
        // so `PRESS_TINT_AMOUNT` went to 20% to keep the press as visible as the value the user approved.
        // See `GlassPress.kt`. **It stays blue while the accent is orange**, which is the second half of
        // the interim mismatch [accentPrimary]'s KDoc describes — the press is the one cue in this palette
        // the user chose by name, and restyling it to harmonise would be restyling their choice.
        pressTint = Color(0xFF2438BD),
        // 6.87:1 at the phase-1 `#FF6B6B` on the SOLID key face, against a required 7:1. Here it
        // measures 7.85:1. Hue unchanged, luminance raised.
        statusDestructive = Color(0xFFFF8080),
        statusSuccess = Color(0xFF34D399),
        textPrimary = Color(0xFFFFFFFF).copy(alpha = 0.92f),
        textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.56f),
        textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.34f),
        // **The aurora is the duo's own pair now** — colour 1, colour 2, colour 1 — because the
        // redesign's brief is that the accent tints the whole app, background included. The violet and
        // blue this entry carried for two phases are gone; `AionPaletteTest` holds the equality.
        auroraViolet = Color(0xFF3A00FF),
        auroraBlue = Color(0xFFFF4A1C),
        auroraDisplay = Color(0xFF3A00FF),
        auroraVioletAlpha = 0.42f,
        auroraBlueAlpha = 0.34f,
        auroraDisplayAlpha = 0.20f,
    )

    val light = AionColors(
        bgBase = Color(0xFFF4F5FA),
        bgRaised = Color(0xFFFFFFFF).copy(alpha = 1f),
        // **The same rule on the other surface: `bg.raised` is white here, so the panel is white at the
        // same 94%.** One value per theme with the same name and the same opacity is what makes a reader
        // who finds one surface find all three — a token that differed per theme would be two decisions
        // wearing one name, and the light theme is where a matte panel is least forgiving anyway, since
        // its aurora alphas are already the highest in the palette.
        bgMatte = Color(0xFFFFFFFF).copy(alpha = 0.94f),
        // **The same 48% as the dark theme, and the same argument: the scrim is a position on one line,
        // and one number places it on both.** The colour is this theme's own near-black rather than the
        // dark theme's `#000000`, for the reason every other pair in this object already gives — these are
        // two surfaces with opposite luminance and one of them cannot be legible over both.
        bgScrim = Color(0xFF14141F).copy(alpha = 0.48f),
        // **The same 9% as the dark theme, over this theme's own near-black rather than over white.**
        // It is that theme's `textPrimary` colour for the same reason `bgScrim` is: the two themes have
        // opposite surface luminance, and a white hairline on a near-white panel is invisible by
        // construction — which is precisely the argument `Drawer.kt` recorded against white@9% before
        // this token existed.
        bgMatteHairline = Color(0xFF14141F).copy(alpha = 0.09f),
        // **Volt's light set, spelled out — `colorsFor(LIGHT, VOLT)` resolves to exactly this.** The
        // light values are the dark hues one step down, derived until they clear 4.5:1 as text on
        // `bg.base`, on the flat fill and on their own wash; the tightest is Flare's light accent on
        // its wash at 4.76:1, and every figure is measured by `AionPaletteTest`. The rule is the one
        // every other pair in this object already follows: **two surfaces with opposite luminance, so
        // one colour cannot be legible on both.** The orange accent this entry carried (`#A03F00`,
        // derived from `#FF7420` for the same reason) left with the single-accent era.
        accentPrimary = Color(0xFF2B00E0),
        accentEquals = Color(0xFFAD3213),
        // **The same relationship the dark theme's pair has** — this theme's primary scaled to 70% of
        // itself, so the two values are one hue at two lightnesses in both themes.
        accentSecondary = Color(0xFF1E009D),
        // **In the light theme the accent as ink is the accent itself**, which already clears 4.5:1 on
        // every surface a figure sits on — no lightening needed, in any duo.
        accentText = Color(0xFF2B00E0),
        textOnAccent = Color.White,
        accentWash = Color(0xFF2B00E0).copy(alpha = 0.14f),
        brandA = Color(0xFF7A52FF),
        brandB = Color(0xFF2B00E0),
        // **The same three opacities as the dark theme over this theme's own near-black rather than over
        // white**, for the reason [bgMatteHairline] gives two lines above and [bgScrim] gives at length:
        // a white edge on a near-white surface is invisible by construction, and 9% of white on a
        // `#F4F5FA` backdrop is a fill nobody can see. `AionPaletteTest` holds the resulting steps and
        // holds them in opposite directions per theme, which is what "this theme's own ink" means.
        // Matte revision: opaque White bg.raised, as in the dark theme — no translucent fill.
        bgFlatFill = Color(0xFFFFFFFF),
        bgFlatHairline = Color(0xFF14141F).copy(alpha = 0.14f),
        bgFlatRule = Color(0xFF14141F).copy(alpha = 0.055f),
        // The same hue as the dark theme's press tint at a higher lightness — HSL(232, 81%, 60%),
        // derived from #2438BD's own HSL(232, 81%, 45%) rather than picked again. **A single press
        // colour for both themes would be the one value in this palette that is not per-theme, and
        // it would be the wrong one in the light theme:** a dark blue is *high* contrast against a
        // near-white key face, so at 20% it composites to #D1D6F1, which reads as a grey smudge rather
        // than a tint. Lifted, it composites to #D8DDFA. **Both figures are lerped from the key
        // face, #FCFDFE — `White @ 76%` over `bg.base`** — and not from the `White` that `bgRaised`
        // below is written as, which is a colour no key ever is. The dark theme has no such step
        // because its `bgRaised` is opaque, so its figures need no such note. The rule every other
        // pair in this object already follows is the reason, and it is worth stating: these are two
        // surfaces with opposite luminance, so one colour cannot be legible on both.
        pressTint = Color(0xFF465CEC),
        // 4.47:1 at the design spec's `#D93A3A` on the SOLID key face against a required 7:1, and
        // 4.28:1 at its `#0E8A5F` against 4.5:1. Here they measure 7.88:1 and 5.26:1.
        statusDestructive = Color(0xFF9E1A1A),
        statusSuccess = Color(0xFF0B7A52),
        textPrimary = Color(0xFF14141F).copy(alpha = 0.92f),
        // 4.38:1 at the phase-1 spec's 58% on bg.base, against a required 4.5:1. Here it
        // measures 4.94:1.
        textSecondary = Color(0xFF14141F).copy(alpha = 0.62f),
        textTertiary = Color(0xFF14141F).copy(alpha = 0.34f),
        // **The duo's own pair, as in the dark theme** — colour 1, colour 2, colour 1 at this theme's
        // lighter alphas.
        auroraViolet = Color(0xFF2B00E0),
        auroraBlue = Color(0xFFAD3213),
        auroraDisplay = Color(0xFF2B00E0),
        auroraVioletAlpha = 0.42f,
        auroraBlueAlpha = 0.34f,
        auroraDisplayAlpha = 0.20f,
    )

    /**
     * **One theme's palette under one duo: the base palette with exactly the duo's fields replaced.**
     *
     * **The base palettes above are Volt spelled out**, so `colorsFor(mode, VOLT)` is the identity on
     * them — `AionPaletteTest` asserts that equality rather than trusting this paragraph, because a
     * Volt value edited in the literals but not in `AccentDuo` (or the reverse) would otherwise
     * publish a base palette that is no duo at all, with the resolution quietly deriving from it.
     * Every other duo is the base with six fields swapped: colour 1, colour 2, the deeper step, the
     * ink variant, the two brand stops — plus the wash, which is colour 1 at its published 14%, and
     * the aurora, which is the duo's own pair. **Nothing else moves**: surfaces, text, status and
     * press colours are the theme's, not the duo's, which is what "the accent tints the whole app"
     * means checked against a component — the tint reaches every surface that reads an accent token
     * and none that does not.
     *
     * A `copy` rather than a second pair of spelled-out palettes per duo, for the reason the matte
     * family gives everywhere in this file: a value spelled eight times is a value that can drift in
     * the ninth place nobody measured. The duo's six values live once, in `AccentDuo`.
     */
    fun colorsFor(mode: ThemeMode, duo: AccentDuo): AionColors {
        val base = if (mode == ThemeMode.DARK) dark else light
        val accent = if (mode == ThemeMode.DARK) duo.darkAccent else duo.lightAccent
        val equals = if (mode == ThemeMode.DARK) duo.darkEquals else duo.lightEquals
        return base.copy(
            accentPrimary = accent,
            accentEquals = equals,
            accentSecondary = if (mode == ThemeMode.DARK) duo.darkSecondary else duo.lightSecondary,
            accentText = if (mode == ThemeMode.DARK) duo.darkText else duo.lightText,
            accentWash = accent.copy(alpha = 0.14f),
            brandA = if (mode == ThemeMode.DARK) duo.darkBrandA else duo.lightBrandA,
            brandB = if (mode == ThemeMode.DARK) duo.darkBrandB else duo.lightBrandB,
            auroraViolet = accent,
            auroraBlue = equals,
            auroraDisplay = accent,
        )
    }
}

data class AionColors(
    /**
     * The screen backdrop, and the floor every translucent surface is composited over. Opaque in
     * both themes, which is what makes it a legal backdrop for `Contrast.ratio`.
     *
     * `AionPaletteTest` also measures key-label and status contrast against this *directly*, as a
     * deliberately dark stand-in for the key face: in the light theme `bg.base` is darker than the
     * surface a SOLID key is painted on. The test asserts that composited key face alongside it, so
     * neither surface is only ever checked on paper, and a SOLID tier that darkens past this would
     * fail rather than pass unnoticed.
     */
    val bgBase: Color,
    /**
     * Raised surfaces: drawer, sheets, and the SOLID key face.
     *
     * Opaque in the dark theme, where it is a legal `Contrast.ratio` backdrop on its own.
     * Translucent in the light one (white @76%), so there `AionPaletteTest` composites it over
     * `bgBase` to get the key face — `Contrast.ratio` refuses a translucent backdrop rather than
     * reading it at full opacity.
     */
    val bgRaised: Color,

    /**
     * The matte panel: **the one surface every sheet of content laid over the aurora is painted with** —
     * the `f(x)` panel, the drawer sheet and the settings sheet alike. **It is deliberately not a member
     * of the 70/20/10 glass budget.** There is no tier for it, it does not blur, and it does not
     * refract: every other surface in this product is glass and reads the background through itself, and
     * a panel that sits over the *keys* has to stop reading them.
     *
     * **One token for all three, and that is the ruling rather than a convenience.** Three surfaces that
     * each needed "nearly opaque" would each have grown a value, and the drift between them would have
     * been invisible in review and obvious on a device — two panels a percent apart on one screen read
     * as a mistake whatever they are. So a reader who finds this finds all three, and a fourth matte
     * surface has exactly one place to be wrong.
     *
     * **92–96%, and both ends of that band are the user's own requirement rather than a figure this
     * palette chose.** The band carries two claims at once — *the aurora is sensed* and *the content
     * beneath is not readable* — and each end is where a different claim begins. **Above it the panel is
     * a flat rectangle** that hides the background the whole product is built on, which is why it is
     * not 100%: at 100% this would be an opaque patch on a screen whose every other surface is
     * translucent, and the patch would read as a hole rather than as a surface. **Below it labels under
     * the panel come through as ghosts**, which is exactly the glass failure this replaces — the drawer
     * it replaces was white at 6% over the backdrop, and you could read the keypad through it.
     *
     * **At the bottom of the band a key face behind the panel is not readable as anything. That is
     * arithmetic about an opacity, not an observation** — nothing in this design has been rendered — and
     * `AionPaletteTest` holds the band rather than the arithmetic, so leaving it is a failing test
     * instead of a decision nobody notices.
     *
     * **`bg.raised`'s own colour at that opacity, in both themes, and the derivation is asserted rather
     * than written down.** The panel has to read as *raised* over the content it covers rather than as
     * part of the backdrop: over `bg.base` it would composite to `bg.base` itself wherever the
     * background was plain, and a drawer with no edge is not a drawer. Over `bg.raised` it keeps the
     * same step above the floor that the `SOLID` key face already has, **and `bgRaised`'s own KDoc is
     * what already names the drawer and the sheets as its surfaces.** A colour of its own would be a
     * second surface colour, and every contrast figure in this design system would pass it without
     * comment — which is why that derivation is a test rather than a note.
     *
     * ## The scrim: one colour, one opacity — and the second alpha this token had, deleted
     *
     * Part C logged the drawer's scrim as an open item for a reason worth keeping: `:app` was reading
     * Material's own scrim default, `DrawerDefaults.scrimColor` — **a baseline token at 32% that this
     * design system does not publish, which is the §3.2 boundary** — and the rule is that the app asks the
     * design system for colours rather than inventing them. **Publishing the colour is the fix.**
     *
     * **This token used to publish the scrim as itself at a lower alpha — `bgMatteScrimFill`, over a
     * `bgMatteScrimAlpha` — and one-keypad Task 6 deleted both.** The ruling that survives is the one
     * underneath: **the matte *surface* does not fragment, and the three matte surfaces in this product
     * are one colour at one opacity.** What is gone is the second alpha, and the reason is in
     * [bgScrim]'s own KDoc at greater length: a scrim built from this token lifts the field instead of
     * dimming it, both of its consumers had already moved to [bgScrim] before the deadline this file set,
     * and a derived colour nothing reads is the shape this project treats as worse than an absent one.
     *
     * **What replaced the "one colour, two alphas" guard, and it is not a like-for-like swap.** That guard
     * compared this token's channels against its own lower-alpha copy. **What stopped a *third* matte
     * surface colour from appearing was always `ScreenWiringTest`, which asks both `:app` sheets to read
     * `colors.bgMatte` and to construct no `Color(` of their own — and that assertion was in place before
     * the pair was deleted.** `KeyGridPopup`'s fill is the third surface, it lives in
     * `:core:designsystem`, and `:app` cannot read this module's sources, so its share of the guard is
     * `KeyGridPopup`'s own KDoc and nothing more. **A reader who wants to know why the drawer and the
     * settings sheet cannot drift apart should go to `ScreenWiringTest`, not to a deleted token.**
     *
     * **The flattening the second alpha existed to prevent is now prevented by the sign.** The sheet is
     * composited *over* the scrim, so at the panel's own 94% the two converge: measured over `bg.base` in
     * the dark theme they composite to **the same eight-bit value in every channel**, 0.45 of a level
     * apart at the largest and 1.029:1 by relative luminance, and the edge is not faint there, it is
     * *absent*. **[bgScrim] is a different colour rather than a lower alpha of this one, so the two cannot
     * converge at any opacity** — and `AionPaletteTest` holds that it spends at least four levels below
     * the backdrop in every channel in both themes, which is an assertion a lower-alpha copy of this
     * token could not have been given at all.
     *
     * **Every "94%" and "48%" in this file is the figure `Color` will actually render, not the literal
     * below.** Alpha is packed into eight bits and read back as `n / 255`, so 0.94f is 240/255 and 0.48f
     * is 122/255 — which is a second reason the arithmetic is worth writing down: **the two alphas are
     * not 94% and 48% but two distinct eight-bit values**, and a scrim at the panel's opacity would be
     * not merely equal but *identical*, the same `ULong`.
     *
     * ## What this token's scrim could never do, which is why there is a second token
     *
     * **`bgMatte` is *lighter* than `bg.base` in both themes, so a scrim built from it lifts the backdrop
     * toward the panel rather than pushing it away.** At 48% that lift measures 1.019:1 in the dark theme
     * and **1.043:1 in the light one — where the entire range from `#F4F5FA` to white is 1.088:1, so
     * almost none of it is available to spend.** A matte scrim is therefore close to inert in the light
     * theme, and in the dark theme it tints rather than dims.
     *
     * **That cost was recorded here rather than taken, and it has been taken: [bgScrim] is a colour
     * *darker* than `bg.base`, and it is what both scrims read** — the drawer's `scrimColor` and the
     * `f(x)` panel's scrim box. **What moved is the role, not the ruling: the matte surface still does not
     * fragment, because this token is still one colour for every matte panel.** Nothing in the
     * arithmetic above is a rendering claim; every figure is over the palette's own values composited at
     * eight bits, which is what a device will do to them.
     */
    val bgMatte: Color,

    /**
     * **A scrim that dims: a colour strictly darker than [bgBase] in both themes**, and the only entry
     * here whose job is to make the screen behind it recede.
     *
     * ## Why this is a second token and not the matte family again
     *
     * **[bgMatte] is *lighter* than [bgBase] in both themes**, so a scrim built from it lifts the field
     * toward the panel rather than pushing it away. That is arithmetic over the palette's own values, and
     * the ruling that put the drawer on one colour with two alphas recorded it as its own cost: at 48%
     * the lift measures **1.019:1 in the dark theme and 1.043:1 in the light one — where the entire
     * range from `#F4F5FA` to white is 1.088:1, so almost none of it is being spent.** **A scrim that
     * lifts the screen is not a scrim**, and closing §3.2 with one colour bought a drawer that is nearly
     * inert in the light theme. This entry is that cost paid.
     *
     * **It is one more token and not a second matte, and the difference is the role.** The matte family
     * is a *surface*: something laid over content that has to stop reading the content through it, and
     * whose fill belongs to its own family of near-opaque panels. A drawer scrim is not that — it is not
     * a surface, it is the absence of one screen in front of another, and the only thing it has to do is
     * make the screen behind it recede. **A surface has to be lighter than what it covers to read as
     * raised; a scrim has to be darker to read as a barrier.** Those two requirements point in opposite
     * directions, which is why one colour could not satisfy both.
     *
     * **Both consumers read it, and one-keypad Task 6 is what made that true.** The drawer's
     * `scrimColor` has read it since Part C closed the §3.2 gap, and Task 6 ruled the `f(x)` panel's own
     * scrim box onto it for the reasons in the paragraph above. **That is also why `bgMatteScrimFill` and
     * `bgMatteScrimAlpha` were deleted in the same commit**: the token existed so a *panel*'s scrim could
     * be a lower alpha of the panel's own colour, and by the deadline this file had set for that decision
     * **no panel read it and the arithmetic said it should not.** A token kept alive by its own test is a
     * token nothing draws, and this project's own phrase for it.
     *
     * ## The figure, and the derivation that moved here with the deletion
     *
     * **48%, and not a number picked for the picture.** The scrimmed field and the sheet are both points
     * on the *one* line running from `bg.base` to the sheet's own colour, so the scrim's separation from
     * the backdrop and the sheet's edge above the scrim are positions on one line and they trade against
     * each other monotonically; balancing the two — each weighted equally, because the ruling is that
     * neither may be spent to buy the other — **solves to `s = a / (1 + a)`, which is 0.4845 at the
     * sheet's 0.94.**
     *
     * **The measurement of that solve on relative luminance, which used to live on the deleted alpha and
     * is here now because this is where the figure is.** Solving the same balance on luminance rather
     * than on position gives **0.454 in the dark theme and 0.480 in the light one**, so the one figure
     * sits within three points of the light theme's exact answer and, in the dark theme, errs toward the
     * *edge* rather than the lift — which is the side the ruling exists to protect, and the dark theme is
     * where the balance is hardest to see because the whole `bg.base`-to-`bg.raised` range there is six
     * levels of red. **48% and not 50%**, which is the round number this figure could have worn and is
     * 0.4845 rounded; **and not 32%**, which is Material's own default and is not published by this
     * design system at all.
     *
     * **So the drawer sheet's edge over its scrim is the edge Task 1 measured** — 3.9 levels and 1.25:1 in
     * the dark theme, 5.4 levels and 1.04:1 in the light one — and what has changed is the direction of
     * the far end.
     *
     * **Which is the point, and it is measurable in both themes.** Composited over `bg.base` at eight
     * bits, [bgScrim] takes the field to `#050508` in the dark theme — four levels of red and eight of blue
     * below the backdrop — and to `#898991` in the light one, 105 to 108 levels below it.
     * **[bgMatte] over the same backdrops at the same 48% goes the other way: `#0C0C14` and `#F9FAFC`,
     * both above** — the figure the deleted token produced, written down here rather than in a test,
     * because it is what a reader who tries the arithmetic will get. **The sign is the whole difference and
     * `AionPaletteTest` asserts it as eight-bit channels**, because `Contrast.ratio` has no direction: it
     * sorts its two luminances and answers *how far apart*, which a lifting scrim and a dimming one satisfy
     * identically.
     *
     * **The dim, and what it costs the dark theme nothing and the light theme a great deal.** Measured on
     * relative luminance over `bg.base`: **1.026:1 in the dark theme and 3.19:1 in the light one**, against
     * 1.019:1 and 1.043:1 for the matte scrim it replaced. **The light theme's is the figure that matters,
     * because 1.043:1 was the near-inert one** — a scrim that moved the backdrop by four percent of its
     * way to white. **The dark theme's 1.026:1 is small in absolute terms and is most of what is
     * available**: `bg.base` to pure black is 1.058:1 there, so this spends 44% of the whole range rather
     * than the 33% the lift spent — in the wrong direction.
     *
     * **The sheet's edge over its scrim improves as well, and that was not a goal.** The scrim and the
     * sheet are two points on one line, so moving the far end away from the sheet moves the sheet's step
     * up too: composited at the sheet's own 94% over the new field, the drawer reads `#0E0E17` against
     * `#050508` where it read `#0F0F18` against `#0C0C14` — **1.060:1 where it was 1.022:1 in the dark
     * theme, and 3.27:1 where it was 1.044:1 in the light one.** Task 1 ruled that edge subtler than it
     * could be; it is now the larger half of the two figures rather than the smaller.
     *
     * **It is one value per theme with the same name, and the two colours differ because the two themes
     * have opposite surface luminance** — the rule every other pair in this object already follows. The
     * dark theme's `bg.base` is `#090910`, so the only colour below it that is not an arbitrary step is
     * `#000000`; the light theme's near-black is `#14141F`, which is the colour `textPrimary` is built
     * from in that theme. **The requirement is that each is below `bg.base` in every channel**, and that
     * is the assertion rather than either hex.
     *
     * ## What is not here, said once
     *
     * **No `bgScrimAlpha`, and no composite helper for `:app`.** Each theme spells the opacity into the
     * colour at its declaration and `:app` reads the finished value, which is the arrangement this entry
     * follows: a scrim is one colour at one opacity, and giving the opacity a second name would be a
     * second decision wearing a first name's coat. **Task 6 took the other half of that away with
     * `bgMatteScrimAlpha`**: there is now exactly one scrim and one number for it in this file, written
     * twice as a literal because a `Color` cannot read a sibling constructor argument.
     */
    val bgScrim: Color,

    /**
     * The hairline a **matte** panel draws its edge with: a 1dp stroke in this theme's own near-white
     * or near-black, at 9%.
     *
     * ## Why it exists, and the cost that made it necessary
     *
     * **Task 1 dropped the drawer's 1dp border and could not put it back.** It went because it was a
     * glass artefact — an edge drawn *because* the surface was meant to be looked through — and it
     * could not return because putting it back needed a hairline colour, which this palette did not
     * publish. `GlassSurface`'s white@9% is a literal private to that file, **and it is the wrong
     * colour in the light theme besides**: white at 9% over a near-white panel is invisible by
     * construction. **So the ruling that stopped `:app` inventing a hex had produced a drawer with no
     * edge, and the debt was deferred to this token rather than paid.**
     *
     * ## The measurement, and it is why 9% is 9%
     *
     * **The panel's own fill is the backdrop the hairline is measured against, and the worst case is
     * the real one:** a panel laid over the scrimmed field, which is where both of its consumers draw
     * it. Composited through the palette's own arithmetic — `bgMatte` at its 240/255 over `bgScrim` at
     * its 122/255 over `bgBase` — the fill reads **`#0E0E17` in the dark theme and `#F8F8F8` in the
     * light one**, and the hairline over that lands 21, 21 and 20 levels away in the dark theme and
     * 21, 21 and 20 in the light one.
     *
     * **The fill's own step is 3.9 levels in the dark theme, which is the whole of the problem.** That
     * is below what a phone resolves in the near-black, and `bgMatte`'s own KDoc already rejects the
     * outcome by name — "a drawer with no edge is not a drawer". **So the hairline is not a nicety on
     * top of a working edge; it is the only thing drawing one in the dark theme.**
     *
     * **9% and not a number chosen for the picture.** It is `GlassSurface`'s own
     * `TRANSLUCENT_BORDER_ALPHA`, reused rather than re-decided: a hairline is a hairline whichever
     * surface it is on, and the one figure this project has already shipped is the one a reader will
     * be comparing against. `AionPaletteTest` holds the 12-level floor it produces — three times the
     * four levels [bgScrim] is held to, and below the twenty it actually reaches — so a hairline that
     * faded to a rounding error is a failing test rather than a decision nobody notices.
     *
     * ## One token and two consumers, which is the whole point
     *
     * **The `f(x)` panel and the drawer sheet are the two surfaces in this product that have to stop
     * being glass**, and they are now the two that draw an edge. Two hairlines would be two decisions
     * that could be two values, and a panel one percent lighter than the sheet beside it reads as a
     * mistake whatever they are — the same argument [bgMatte] makes for the fill. **So the width is
     * [AionShapes.matteHairline] and the colour is this, and a reader who finds one finds both.**
     *
     * **What it is not: a replacement for the fill's own step.** The hairline is 1dp of a resolvable
     * difference on a surface whose fill already steps 3.9 levels above its scrim; it is what makes that
     * step visible, not what creates it. **And nothing here has been rendered** — every figure above is
     * arithmetic over the palette's own values composited at eight bits, which is what a device will
     * do to them and not the same thing as a device having done it.
     */
    val bgMatteHairline: Color,

    /**
     * **Colour 1 of the active duo — and it was the aurora's violet for the whole of phases 1 and 2.**
     *
     * **History, because a reader who finds this entry needs to know why it reads the way it does.**
     * For two phases `accentPrimary` and `auroraViolet` were both `#8B7CFF`, and the `=` key, the held
     * operator and the aurora's largest blob were literally one colour. When the user chose `#FF7420`
     * for the converter the accent moved and the aurora deliberately did not — **an interim mismatch
     * held apart by test on exactly that ground**: the calculator was a screen nobody had asked to
     * change, and re-tinting its whole field to match a different screen's brief was the repair this
     * entry existed to refuse. **The iOS full redesign is that ask arriving.** The accent is now one of
     * four duos (`AccentDuo`), it tints the whole app by the user's explicit brief, and the aurora is
     * derived from the duo — colour 1, colour 2, colour 1 — which `AionPaletteTest` now asserts as an
     * equality in every duo and mode. The interim's condition (the user flattening the calculator) is
     * met by the redesign flattening it into the new key treatment, so the separation this entry used
     * to hold is recorded here as history rather than still enforced as law.
     *
     * ## The two themes' values are different, and both are measured
     *
     * **Each duo carries a dark set and a light set** — the dark values are the user's colours, the
     * light values the same hues one step down — because two surfaces with opposite luminance cannot
     * share one colour, which is the rule every pair in this object already follows. `AionPaletteTest`
     * measures every duo on every surface a figure sits on, in both modes; see `AccentDuo`'s KDoc for
     * the sets and [accentText] for why colour 1 as *ink* is its own token in the dark theme.
     */
    val accentPrimary: Color,

    /**
     * **The accent's own hue at a deeper step, in both themes, and never a second hue.**
     *
     * **`accentSecondary` was `#5B8CFF` — the aurora's blue — and "harmonise it with the accent" is
     * therefore a change of family and not a change of lightness.** That makes the relationship worth
     * holding rather than describing: a secondary that drifted into another hue family would pass every
     * legibility assertion in this file, because two legible colours satisfy contrast with no relation at
     * all between them. `AionPaletteTest` measures the hue of both entries in both themes and requires
     * them to agree to within 2° of each other and to 4° across the two themes.
     *
     * **It has one consumer** — `TokenGallery`, which prints every published colour — **and that is
     * recorded rather than fixed.** A token with a single gallery reader is the shape this project keeps
     * removing, and the reason it is still here is that `accentSecondary` was published in phases 1 and 2
     * and deleting it would change a count in a test to remove a published value. **What would make it
     * worth keeping is a second caller, and the natural one is the accent wash's deeper step.**
     */
    val accentSecondary: Color,

    /**
     * **The accent pressed into a surface at 14%, and it is one value for both themes.**
     *
     * ## What it is for, and that is the selected unit row's fill
     *
     * **The converter marks the row the user is converting *to* in exactly two ways — this wash and the
     * accent on the row's symbol and figure — and it dropped the accent *border* it used to draw, because
     * a 2dp outline inside a 48dp row reads as a box and the mockup this came from marks the row with a
     * fill.** §4.9's "never colour alone" is answered by the fill and the type together rather than by a
     * fill and a weight: the wash is a large area and the accent is applied to the two strings in it,
     * **so a row whose wash failed to render would still read as accented, and a row whose accent failed
     * would still read as marked.**
     *
     * ## 14%, and why it is not the glass tier's 16%
     *
     * **`GlassStyle.ACCENT` paints the accent at 16% because it has a blur underneath to sit on, and
     * this surface has none.** Over the converter's own backdrop the wash composites to `#2B1812` in the
     * dark theme and `#EBDBD7` in the light one, and `AionPaletteTest` measures the accent *on that
     * composite* — 7.06:1 dark, 4.93:1 light — because a wash that swallowed its own accent would leave
     * the selected row marked by its fill alone, which is the failure the accent text exists to prevent.
     *
     * **One figure for both themes and not a derived one**, for the reason [bgScrim] gives: `Color`
     * cannot read a sibling constructor argument, so each theme spells it and the test holds the two
     * equal. **The colour is each theme's own [accentPrimary]**, so a selected row is *this* accent
     * pressed into the surface rather than a fourth accent nobody chose.
     */
    val accentWash: Color,

    /**
     * **Colour 2 of the duo: the `=` key's fill, and nothing else.**
     *
     * **Operators take [accentPrimary]; the equals key alone takes this.** The split is the redesign's
     * core rule — *operators always colour 1, `=` always colour 2* — and it is two tokens rather than
     * one token read at two call sites because a second reader of `accentPrimary` on the equals key
     * would be invisible in review and obvious on the keypad. `AionPaletteTest` measures a white
     * glyph on this fill in every duo and mode (4.5:1 in the light theme, WCAG's 3:1 large-text bar
     * in the dark one, where the user's own values land at 3.12:1 and 3.36:1 under white).
     */
    val accentEquals: Color,

    /**
     * **Colour 1 as ink: the only accent token a composable may draw text in.**
     *
     * **Two of the four dark colour-1 values measure near 2:1 on the flat fill** — `#3A00FF` at
     * 2.05:1, `#A4133C` at 2.13:1 — because they were chosen as fills with a white glyph on them, and
     * the reciprocal measurement is the comfortable one. So the converter's hero figure, the selected
     * row's figure and symbol, the focused matrix cell's border and the converter's cursor read this
     * token: colour 1 unchanged where it already clears 4.5:1 as text, lightened toward white where
     * it does not (dark Volt, dark Burgundy). `AccentDuo`'s KDoc carries the derivation; this entry
     * is where a reader of the palette finds it.
     */
    val accentText: Color,

    /**
     * **The ink that sits on an accent fill: white in both themes, under every duo.**
     *
     * The reciprocal of [accentText]'s problem — colour 1 as a *fill* is measured with a white
     * glyph on it (`AionPaletteTest`, 3:1 large text in the dark theme, 4.5:1 in the light), so
     * a label on `accentPrimary` or `accentEquals` reads this token instead of spelling
     * `Color.White` at the call site, which is what let a converter component carry a literal
     * colour no test could fail on. One value for both themes, because the fills it sits on are
     * the duo's saturated hues in both modes.
     */
    val textOnAccent: Color,

    /**
     * **The wordmark gradient's bright stop, per mode.**
     *
     * **A logo gradient is a graphic rather than text, so no 4.5:1 claim is made for either stop** —
     * what is pinned is the pair, so a future edit is a choice with a measurement attached rather
     * than a drift. In the dark theme these are the preview's bright pairs; in the light theme the
     * bright stops wash out against a near-white field (Emerald's `#3ED6A5` measures 1.70:1 on
     * `bg.base`), so the light pair uses the darker members. See `AccentDuo`'s KDoc.
     */
    val brandA: Color,

    /**
     * **The wordmark gradient's deep stop, per mode — the light accent itself, in every duo's light
     * set.** See [brandA].
     */
    val brandB: Color,

    /**
     * **A flat surface's fill: this theme's own ink at 9%, and it is the only fill the converter's
     * surfaces have.**
     *
     * ## Why a flat surface needs its own token rather than the glass tier's own alpha
     *
     * **`GlassStyle.TRANSLUCENT` is white at 6% — raised to 9.6% on a device that cannot blur, because
     * the fill is doing the work the blur would otherwise do.** This surface is not glass, reads nothing
     * through itself, and is drawn on a backdrop with no aurora behind it, **so the tier's compensating
     * logic is answering a question this surface does not have.** 9% is the design's own figure and it is
     * a *flat* alpha: no `canBlur`, no compensation, one number that renders the same on every device.
     *
     * ## 9% and not a number chosen for the picture
     *
     * **It is the matte hairline's own figure, [bgMatteHairline], reused rather than re-decided** — a
     * flat edge and a flat fill are the same material at two roles, and this palette already states the
     * number once. **Over the dark backdrop it composites to `#1F1F26`** and over the light one to
     * `#E0E1E6`, which is a surface you can see and which is nowhere near opaque: **the whole claim of a
     * flat design is that its structure is carried by edges rather than by elevation, and a fill that
     * cannot be seen takes the edges with it.**
     *
     * **It is the converter's own ink and not a colour of its own**, for [bgMatte]'s reason — one
     * surface carrying one value per theme, so a reader who finds one flat surface finds every flat
     * surface. `AionPaletteTest` holds the channels against [textPrimary] and the alpha against 9% read
     * back at eight bits.
     *
     * **One screen reads these three tokens: the converter.** The calculator, the settings screen, the
     * history screen and the galleries keep their glass and their aurora, and the flat family is not a
     * second surface system in this design — it is one screen's worth of surfaces, published so that the
     * screen has no literal colours or alphas at a call site.
     */
    val bgFlatFill: Color,

    /**
     * **A flat surface's edge: this theme's own ink at 14%, and on a flat design it is the edge.**
     *
     * ## Why 14% when the matte hairline is 9%
     *
     * **A matte panel has a fill that steps above its backdrop, so its hairline only has to make that
     * step visible. A flat surface on the converter is a step of 22 levels above `bg.base`, and the mockup
     * this came from resolved its own edge at 14% for exactly that reason: with nothing else in the
     * composition — no blur, no glow, no top highlight — the hairline *is* the surface's only cue that it
     * is a surface at all.** Raising it is what keeps a flat chip from reading as a line of text.
     *
     * ## The width is [AionShapes.matteHairline] and only the colour is new
     *
     * **A hairline is a hairline whichever material it is on, and this palette already states the 1dp.**
     * The colour is what tells a matte edge from a flat one, and `AionPaletteTest` holds that the two
     * themes' flat edges run in **opposite** directions — the dark one above its own fill, the light one
     * below it — because that is what "this theme's own ink" means and because a single `White @ 14%` in
     * both themes is an invisible edge on a near-white surface.
     *
     * **It must spend at least 12 eight-bit levels or it is not an edge**, and the threshold is
     * [bgMatteHairline]'s own, reused: the token produces 31, 31 and 30 levels in the dark theme and 29,
     * 29 and 28 in the light one, so a hairline that faded to a rounding error would be roughly six
     * levels of margin rather than a coin flip.
     */
    val bgFlatHairline: Color,

    /**
     * **A rule between two flat things: this theme's own ink at 5.5%, and it is the unit list's row
     * separator.**
     *
     * ## Why the weakest of the three, and why it is still asserted
     *
     * **A hairline draws an edge and a rule divides an area, and the second needs less of the eye than
     * the first.** Seventeen rows carry seventeen rules on the converter, and a screen whose every row
     * is bounded as strongly as its controls would read as a table of boxes rather than as a list.
     *
     * **5.5% is the design's own figure rather than a number chosen here**, and it is over the **screen's
     * `bg.base`** rather than over the flat fill, because the unit list draws no fill of its own —
     * `ConversionUnitRow`'s own KDoc says a row is text on a known backdrop. **So it composites to
     * 13 and 14 levels above `bg.base` in the dark theme and 12 and 13 below it in the light one, and
     * `AionPaletteTest` holds the same 12-level floor [bgMatteHairline] holds** rather than a lower one
     * for a weaker token — the floor is about what a phone resolves, not about how important the line is.
     */
    val bgFlatRule: Color,

    /**
     * The colour a press travels toward, and it is **deliberately not `accentPrimary`.**
     *
     * An earlier version of the press tinted toward the accent, on the reasoning that pressing a key
     * briefly promoted it toward the accent cue and so reinforced the 70/20/10 hierarchy. That
     * reasoning was sound and the user overrode the colour anyway, which leaves the argument in place
     * but changes what it justifies: a press that moves toward a colour the *resting* tiers do not
     * wear is no longer a promotion between tiers, it is a cue of its own that happens to belong to
     * the same blue family as the aurora. **It is not `accentSecondary` either**, because until the
     * accent changed that one was `#5B8CFF` — the aurora's blue and the `=` key's — and a press cue
     * that reused it would be indistinguishable from the accent tier at the moment the tier is least
     * legible, mid-press, when the fill is mid-lerp.
     *
     * **It stayed blue through the accent change, and that is a decision rather than an oversight.**
     * It is the one colour in this palette the user picked by name; harmonising it would be restyling
     * their choice on the strength of a different screen's brief. **The press is blue and the accent is
     * orange, so a press cannot be read as a promotion into the accent tier even at a glance** — which
     * strengthens the argument the paragraph above makes rather than weakening it.
     *
     * It is a palette colour rather than a literal in `GlassPress.kt` for the reason every other
     * colour here is: two themes with opposite surface luminance, and a literal is a value that only
     * ever gets checked on the theme it was written in.
     */
    val pressTint: Color,
    val statusDestructive: Color,
    val statusSuccess: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val auroraViolet: Color,
    val auroraBlue: Color,
    val auroraDisplay: Color,
    val auroraVioletAlpha: Float,
    val auroraBlueAlpha: Float,
    val auroraDisplayAlpha: Float,
) {
    val auroraVioletFill: Color get() = auroraViolet.copy(alpha = auroraVioletAlpha)
    val auroraBlueFill: Color get() = auroraBlue.copy(alpha = auroraBlueAlpha)
    val auroraDisplayFill: Color get() = auroraDisplay.copy(alpha = auroraDisplayAlpha)
}
