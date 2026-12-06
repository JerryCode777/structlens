package io.github.jerrycode777.structlens.core.agent.openrouter

/**
 * What the user configured for OpenRouter. The key is typed in at runtime and kept on the device;
 * it is never part of the app, and [toString] hides it so it cannot end up in a log by accident.
 *
 * Without a key of their own, the user may choose the contest demo access instead: requests then go
 * to [DEMO_ENDPOINT], a Worker of the author's that adds a spending-limited key on its side and keeps
 * nothing. An own key always wins over the demo access.
 */
class OpenRouterSettings(
    val apiKey: String,
    /** Any OpenRouter model id that accepts images and tool calls. */
    val model: String = DEFAULT_MODEL,
    /** Ask OpenRouter to route only to providers that do not keep or train on the data sent. */
    val denyDataCollection: Boolean = true,
    /** The user chose the contest demo access. It is used only while no own key is set. */
    val demoAccess: Boolean = false,
) {
    /** True when requests go through the demo access: it is chosen and there is no own key. */
    val usesDemoAccess: Boolean get() = demoAccess && apiKey.isBlank()

    override fun toString(): String =
        "OpenRouterSettings(model=$model, denyDataCollection=$denyDataCollection, demoAccess=$demoAccess, " +
            "apiKey=<hidden>)"

    companion object {
        /**
         * Default model. It accepts image input and tool calls and is among the cheapest models
         * that do, which matters because every user pays with their own key.
         */
        const val DEFAULT_MODEL = "anthropic/claude-haiku-5.5"

        /**
         * The contest demo access: the author's Cloudflare Worker (`proxy/` in the repository). It takes
         * OpenRouter's request format, accepts only [DEFAULT_MODEL] and needs no key from the app. A
         * public address, not a secret.
         */
        const val DEMO_ENDPOINT = "https://structlens-demo.quiet-wildflower-49a8.workers.dev/v1/chat/completions"

        /** The settings of the demo access: no key, the default model, and only providers that keep nothing. */
        fun forDemoAccess(): OpenRouterSettings =
            OpenRouterSettings(apiKey = "", model = DEFAULT_MODEL, denyDataCollection = true, demoAccess = true)
    }
}
