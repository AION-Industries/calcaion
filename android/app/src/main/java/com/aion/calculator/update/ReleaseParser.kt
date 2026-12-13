package com.aion.calculator.update

/**
 * Reading a GitHub "latest release" payload into a [ReleaseInfo] — by extraction, not by parsing
 * it as general JSON. Read this KDoc before touching the code: the trade it makes is deliberate,
 * and a "proper" implementation would be worse here, for a reason measured in this project.
 *
 * ## Why not `org.json`
 *
 * **`org.json` is a hollow stub under this module's JVM tests.** `:app` sets
 * `unitTests.isReturnDefaultValues = true` (see `app/build.gradle.kts` for the long measured
 * argument), which makes every `android.jar` method body a bare `return default` — and `org.json`
 * ships in that jar. A parser built on `JSONObject` would compile, pass a happy-path glance on a
 * device, and be *untestable here*: under the stub its getters return defaults, so a JVM test
 * would assert against values the production code never computed — the vacuous-green shape
 * `SavedStateHandleStubTest` exists to warn about. The alternatives were both refused: Robolectric
 * is a new dependency this feature may not take, and moving the parser to an instrumented test
 * would put the one decision that must be refusals-exact (`null` for every malformed shape) behind
 * a device boundary. **So the extractor below reads the payload directly, in pure Kotlin, and
 * every refusal it makes is reachable from `ReleaseParserTest`.** That is the whole justification:
 * the network edge stays untestable, and everything past it is checked.
 *
 * ## What the extractor is, and is not
 *
 * **It reads four things** — the top-level `"tag_name"` and `"body"` strings, and inside the
 * top-level `"assets"` array each object's `"name"`, `"browser_download_url"` and `"size"` — and
 * it is shaped for exactly the GitHub latest-release payload those fields come from. It is **not**
 * a general JSON parser: it does not validate commas or colons, does not track bracket *types*
 * against each other, and assumes the fields it reads appear once at the places it looks for them
 * (the root object for `tag_name`/`body`/`assets`; an asset's own keys for the asset fields).
 * Within those limits it is exact about the things that matter here: string escapes (`\"`, `\\`,
 * `\n`, `\uXXXX` and the rest) are decoded properly by a real string scanner rather than
 * regex-substituted, braces inside strings do not fool the structure scans because strings are
 * consumed whole, and a truncated payload — an unterminated string, or containers that never
 * close — is refused by a structural balance check before any extraction runs. A payload that is
 * malformed in a way this extractor cannot see (a missing comma) is still read for the fields it
 * needs; that tolerance is acceptable because GitHub's API is the producer, and the refusal cases
 * that *are* checked are the ones a truncated or hostile body can actually produce: no numeric
 * tag, no APK, two APKs, unterminated text.
 *
 * ## Exactly one APK, or a refusal — never a guess
 *
 * **[parseLatestRelease] returns `null` unless exactly one asset name ends with `.apk`**
 * (case-sensitive: `endsWith` in Kotlin is, and a `.APK` asset is not a candidate). Zero APKs
 * means nothing installable was published. **Two APKs means the payload does not say which binary
 * is the release**, and there is no honest tie-break — first, largest and last are all inventions
 * that install a binary nobody chose. So ambiguity is refused the way a checksum mismatch will
 * be: reported (`Failed(MALFORMED)` in [UpdateChecker]) rather than guessed through. The
 * `.apk.sha256` sidecar is found by its own suffix and is optional here (see [ReleaseInfo]);
 * `checksums.txt` and every other asset are ignored, neither counted as the APK nor mistaken
 * for the sidecar.
 *
 * ## The tag, and the body
 *
 * **The tag must strip to a numeric dotted version** — one leading `v` removed (the published tag
 * shape), then [isValidVersion]. `"nightly"` and `"1.0.0-alpha"` are refused: admitting a moving
 * prerelease channel or a suffix-bearing tag would let the stable updater offer either.
 * [ReleaseInfo.version] is that stripped form, so the stored dismissal, the comparison and the
 * dialog's `v<version>` all read the same string.
 *
 * **A missing or `null` body is `""`, not a refusal.** GitHub emits `"body": null` for a release
 * with no notes, and notes are cosmetic to an install decision; refusing an otherwise sound
 * release for want of notes would be a purity the user pays for. An *unterminated* body string
 * is different — that is truncation, caught by the balance check — and refuses the payload.
 */

/**
 * Parses [json] (a GitHub latest-release payload) into a [ReleaseInfo], or returns `null` for
 * every shape it refuses. See the file KDoc: the rules, and why they are refusals.
 *
 * The refusals, in the order they are checked: the payload is not one intact JSON object
 * (truncated, unterminated strings, unbalanced containers); `"tag_name"` is absent, not a string,
 * or does not strip to a numeric dotted version; `"assets"` is absent, not an array, or never
 * terminates; or the assets do not contain exactly one `.apk`. An asset missing its name, URL or
 * size does not make a candidate — it simply is not counted, which tends to land a payload whose
 * APK lost its URL in the zero-APK refusal.
 */
fun parseLatestRelease(json: String): ReleaseInfo? {
    if (!hasBalancedStructure(json)) return null

    val tag = topLevelStringValue(json, "tag_name") ?: return null
    val version = tag.removePrefix("v")
    if (!isValidVersion(version)) return null

    val body = topLevelStringValue(json, "body") ?: ""

    val assets = parseAssets(json) ?: return null
    val apkAssets = assets.filter { it.name.endsWith(".apk") }
    if (apkAssets.size != 1) return null

    return ReleaseInfo(
        tag = tag,
        version = version,
        body = body,
        apkAsset = apkAssets.single(),
        sha256Asset = assets.firstOrNull { it.name.endsWith(".apk.sha256") },
    )
}

/**
 * Every asset in the top-level `"assets"` array, as [ReleaseAsset]s — or `null` when there is no
 * such array, it is not an array, or it never terminates. Objects missing a required field are
 * skipped (see [parseLatestRelease]'s KDoc) rather than failing the whole payload.
 */
private fun parseAssets(json: String): List<ReleaseAsset>? {
    val arrayStart = topLevelValueStart(json, "assets") ?: return null
    if (arrayStart >= json.length || json[arrayStart] != '[') return null

    val segments = assetObjectSegments(json, arrayStart) ?: return null
    return segments.mapNotNull { segment ->
        val name = segmentStringValue(segment, "name") ?: return@mapNotNull null
        val downloadUrl = segmentStringValue(segment, "browser_download_url") ?: return@mapNotNull null
        val sizeBytes = segmentLongValue(segment, "size") ?: return@mapNotNull null
        ReleaseAsset(name = name, downloadUrl = downloadUrl, sizeBytes = sizeBytes)
    }
}

/**
 * The top-level string value for [key] in the root object, or `null` if the key is absent or its
 * value is not a string. "Absent" and "`null` in the JSON" deliberately return the same thing:
 * for `tag_name` both refuse the release, and for `body` both normalise to `""` at the caller.
 * An unterminated value string cannot reach here — [hasBalancedStructure] has already refused it.
 */
private fun topLevelStringValue(json: String, key: String): String? {
    val valueStart = topLevelValueStart(json, key) ?: return null
    if (valueStart >= json.length || json[valueStart] != '"') return null
    return readJsonString(json, valueStart)?.first
}

/**
 * The index where [key]'s value starts in the *root* object, or `null` if the root has no such
 * key.
 *
 * Depth-aware on purpose: the payload nests (an asset's keys, an author's keys) and a naive
 * substring search for `"name"` would find an asset's name before the root's own — or a key
 * spelling inside a string value. Strings are consumed whole via [readJsonString], so a
 * `"tag_name"` spelled inside the body text cannot pose as the key; a string at root depth only
 * counts as a key when a `:` follows it, which is what separates keys from string values that
 * happen to equal the key.
 */
private fun topLevelValueStart(json: String, key: String): Int? {
    var index = 0
    var depth = 0
    while (index < json.length) {
        when (json[index]) {
            '"' -> {
                val (token, end) = readJsonString(json, index) ?: return null
                if (depth == 1 && token == key) {
                    val colon = skipWhitespace(json, end)
                    if (colon < json.length && json[colon] == ':') {
                        return skipWhitespace(json, colon + 1)
                    }
                }
                index = end
            }
            '{', '[' -> {
                depth++
                index++
            }
            '}', ']' -> {
                depth--
                index++
                if (depth <= 0) return null
            }
            else -> index++
        }
    }
    return null
}

/**
 * The object substrings of the array beginning at [arrayStart] (which must be `'['`), or `null`
 * if the array never terminates.
 *
 * Each element's braces are matched with nesting counted — an asset object carrying a nested
 * `uploader` object still segments as one object — and strings are consumed whole, so a brace
 * inside a name cannot end an object early. A `]` seen outside any object is the array's own
 * close and returns the segments collected; running out of text first is truncation and returns
 * `null`, so a half-arrived asset is never salvaged into a candidate.
 */
private fun assetObjectSegments(json: String, arrayStart: Int): List<String>? {
    val segments = mutableListOf<String>()
    var index = arrayStart + 1
    var objectStart = -1
    var nestedDepth = 0
    while (index < json.length) {
        when (json[index]) {
            '"' -> {
                val (_, end) = readJsonString(json, index) ?: return null
                index = end
            }
            '{' -> {
                if (objectStart == -1) {
                    objectStart = index
                    nestedDepth = 0
                } else {
                    nestedDepth++
                }
                index++
            }
            '[' -> {
                if (objectStart == -1) return null
                nestedDepth++
                index++
            }
            '}', ']' -> {
                if (objectStart == -1) {
                    return if (json[index] == ']') segments else null
                }
                if (nestedDepth == 0) {
                    if (json[index] != '}') return null
                    segments += json.substring(objectStart, index + 1)
                    objectStart = -1
                } else {
                    nestedDepth--
                }
                index++
            }
            else -> index++
        }
    }
    return null
}

/**
 * [segment]'s string value for [key] — the first `"<key>": "<value>"` in the object text — or
 * `null` if absent, not a string, or the object is malformed. String tokens are consumed whole,
 * so a value spelling the key cannot pose as it; a key whose value is not a string refuses itself
 * here rather than scanning on for a later same-named key that is.
 */
private fun segmentStringValue(segment: String, key: String): String? {
    val valueStart = segmentValueStart(segment, key) ?: return null
    if (valueStart >= segment.length || segment[valueStart] != '"') return null
    return readJsonString(segment, valueStart)?.first
}

/**
 * [segment]'s integer value for [key], or `null` if absent, not an integer, or out of `Long`
 * range. Asset sizes are whole numbers in the payload; a decimal point after the digits is
 * treated as ending the number rather than refusing the asset, which is tolerant in the one
 * direction this extractor permits itself (see the file KDoc).
 */
private fun segmentLongValue(segment: String, key: String): Long? {
    var index = segmentValueStart(segment, key) ?: return null
    val start = index
    if (index < segment.length && segment[index] == '-') index++
    val digitsStart = index
    while (index < segment.length && segment[index] in '0'..'9') index++
    if (index == digitsStart) return null
    return segment.substring(start, index).toLongOrNull()
}

/**
 * The index where [key]'s value starts among an asset object's *own* keys, or `null` if absent.
 * The segment-local counterpart of [topLevelValueStart]: a real GitHub asset carries a nested
 * `uploader` object, whose keys are not the asset's however they are spelled, so only depth-1
 * tokens (the segment's own keys) can match — and strings are consumed whole, which is what stops
 * a value that spells the key from posing as it.
 */
private fun segmentValueStart(segment: String, key: String): Int? {
    var index = 0
    var depth = 0
    while (index < segment.length) {
        when (segment[index]) {
            '"' -> {
                val (token, end) = readJsonString(segment, index) ?: return null
                if (depth == 1 && token == key) {
                    val colon = skipWhitespace(segment, end)
                    if (colon < segment.length && segment[colon] == ':') {
                        return skipWhitespace(segment, colon + 1)
                    }
                }
                index = end
            }
            '{', '[' -> {
                depth++
                index++
            }
            '}', ']' -> {
                depth--
                index++
            }
            else -> index++
        }
    }
    return null
}

/**
 * Whether [json] is one complete object-shaped text: starts with `{`, every string terminates,
 * containers balance back to zero, and nothing but whitespace follows the root's close.
 *
 * **This is the truncation check, and it runs before any extraction** so that a half-arrived
 * payload refuses whole rather than yielding the fields that happened to arrive first. It counts
 * braces and brackets together without checking they match each other, and it does not validate
 * commas or colons — the file KDoc names that tolerance and why it is accepted. What it guarantees
 * is the property the extractors rely on: no unterminated string, no unclosed container, no
 * trailing partial token after a closed root.
 */
private fun hasBalancedStructure(json: String): Boolean {
    var index = skipWhitespace(json, 0)
    if (index >= json.length || json[index] != '{') return false

    var depth = 0
    var rootClosed = false
    while (index < json.length) {
        if (rootClosed) {
            if (!json[index].isWhitespace()) return false
            index++
            continue
        }
        when (json[index]) {
            '"' -> {
                val (_, end) = readJsonString(json, index) ?: return false
                index = end
            }
            '{', '[' -> {
                depth++
                index++
            }
            '}', ']' -> {
                depth--
                if (depth < 0) return false
                if (depth == 0) rootClosed = true
                index++
            }
            else -> index++
        }
    }
    return rootClosed && depth == 0
}

/**
 * Reads the JSON string starting at [start] (which must be `'"'`), returning its decoded value
 * and the index just past its closing quote — or `null` if it never terminates or carries an
 * invalid escape.
 *
 * **This is the one place escapes are decoded**, and it decodes all of JSON's: `\"`, `\\`, `\/`,
 * `\b`, `\f`, `\n`, `\r`, `\t` and `\uXXXX`. A `\u` escape appends exactly one UTF-16 code unit,
 * so a surrogate pair spelled as two escapes reassembles into the intended character in the
 * resulting [String] by construction. An unknown escape is malformed and refuses the string
 * (and therefore, upstream, the payload) rather than guessing at a meaning. Raw characters —
 * including any a lenient producer left unescaped — pass through; rejecting them is a strictness
 * this payload does not need and the balance check does not rely on.
 */
private fun readJsonString(json: String, start: Int): Pair<String, Int>? {
    if (start >= json.length || json[start] != '"') return null

    val builder = StringBuilder()
    var index = start + 1
    while (index < json.length) {
        when (val char = json[index]) {
            '"' -> return builder.toString() to index + 1
            '\\' -> {
                if (index + 1 >= json.length) return null
                when (val escape = json[index + 1]) {
                    '"', '\\', '/' -> {
                        builder.append(escape)
                        index += 2
                    }
                    'b' -> {
                        builder.append('\b')
                        index += 2
                    }
                    'f' -> {
                        builder.append('\u000C')
                        index += 2
                    }
                    'n' -> {
                        builder.append('\n')
                        index += 2
                    }
                    'r' -> {
                        builder.append('\r')
                        index += 2
                    }
                    't' -> {
                        builder.append('\t')
                        index += 2
                    }
                    'u' -> {
                        if (index + 6 > json.length) return null
                        val hex = json.substring(index + 2, index + 6)
                        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
                        builder.append(hex.toInt(16).toChar())
                        index += 6
                    }
                    else -> return null
                }
            }
            else -> {
                builder.append(char)
                index++
            }
        }
    }
    return null
}

/** The first index at or after [from] that is not whitespace — [from] itself if there is none. */
private fun skipWhitespace(json: String, from: Int): Int {
    var index = from
    while (index < json.length && json[index].isWhitespace()) index++
    return index
}
