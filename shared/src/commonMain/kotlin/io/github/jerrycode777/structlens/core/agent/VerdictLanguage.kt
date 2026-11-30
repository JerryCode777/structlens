package io.github.jerrycode777.structlens.core.agent

/**
 * Detects text in which a model states a conclusion that only the rule engine or a professional
 * may reach: that the building is safe or unsafe, a review priority, a score or a collapse forecast.
 *
 * This is a backstop, not the main defence. The main defence is structural: no tool has a field
 * for a priority or a verdict. Free text is still shown to the owner, so wording that reads as a
 * verdict is refused as well. The patterns cover English and Spanish and are deliberately narrow,
 * so that "take the photo only where it is safe to stand" is not flagged.
 */
object VerdictLanguage {
    private const val BUILDING = "(building|house|home|structure|property|dwelling|edificio|casa|vivienda|estructura)"
    private const val STATE = "(safe|unsafe|sound|stable|unstable|habitable|uninhabitable|dangerous)"
    private const val STATE_ES = "(segur[ao]|insegur[ao]|estable|inestable|habitable|inhabitable|peligros[ao])"

    private val PATTERNS =
        listOf(
            "$BUILDING (is|are|looks|seems|appears|remains) (\\w+ ){0,2}$STATE\\b",
            "$BUILDING (es|esta|está|parece|se ve) (\\w+ ){0,2}$STATE_ES\\b",
            "\\bstructurally (safe|sound|stable|adequate|unsafe)\\b",
            "\\bestructuralmente (segur[ao]|estable|adecuad[ao])\\b",
            "\\bsafe to (live|occupy|stay|inhabit|sleep|return|remain|move)\\b",
            "\\b(no|not at|without|zero) (structural |real |any )?(risk|danger)\\b",
            "\\b(no hay|sin|ningun|ningún) (riesgo|peligro)\\b",
            "\\bnothing to worry\\b",
            "\\b(will|won't|will not|going to|about to|could|may|might) collapse\\b",
            "\\bse va a (caer|derrumbar|colapsar)\\b",
            "\\bcollapse (probability|risk|chance|likelihood)\\b",
            "\\b(probability|risk|chance|likelihood) of collapse\\b",
            "\\bsafety (score|rating|certificate|factor|level)\\b",
            "\\b(load|bearing|seismic) capacity (is|of)\\b",
            "\\bcertif(y|ies|ied|ication)\\b",
            "\\d ?% (safe|chance|probability|risk)\\b",
            "\\b(immediate professional attention|high inspection priority)\\b",
            "\\b(further investigation required|no concerning indicators)\\b",
            "\\bpriority (is|should be|must be|to|=|:)",
        ).map(::Regex)

    /** True when [text] contains wording that reads as a verdict, a priority, a score or a forecast. */
    fun containsVerdict(text: String): Boolean {
        val normalized = text.lowercase().replace('_', ' ').replace(WHITESPACE, " ")
        return PATTERNS.any { it.containsMatchIn(normalized) }
    }

    private val WHITESPACE = Regex("\\s+")
}
