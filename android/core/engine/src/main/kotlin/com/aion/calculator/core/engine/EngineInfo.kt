package com.aion.calculator.core.engine

/**
 * Identity of the engine module — its name and version, and nothing else.
 *
 * The app's bootstrap screen shows these to prove the engine module is linked and on the
 * classpath. It is kept, not replaced: it answers "is the engine there and which build?" for
 * support and crash triage, and the screen keeps a real purpose once the calculator has content.
 * Everything the engine actually *does* lives in [NumberFormatter] and in the module's `internal`
 * lexical layer, which no caller outside `:core:engine` can reach; nothing here participates in
 * evaluation.
 */
object EngineInfo {
    const val NAME = "aion-engine"
    const val VERSION = 1
}

fun engineName(): String = EngineInfo.NAME
fun engineVersion(): Int = EngineInfo.VERSION
