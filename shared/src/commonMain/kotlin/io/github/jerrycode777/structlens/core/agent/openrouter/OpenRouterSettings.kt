package io.github.jerrycode777.structlens.core.agent.openrouter

/**
 * What the user configured for OpenRouter. The key is typed in at runtime and kept on the device;
 * it is never part of the app, and [toString] hides it so it cannot end up in a log by accident.
 */
class OpenRouterSettings(
    val apiKey: String,
    /** Any OpenRouter model id that accepts images and tool calls. */
    val model: String = DEFAULT_MODEL,
    /** Ask OpenRouter to route only to providers that do not keep or train on the data sent. */
    val denyDataCollection: Boolean = true,
) {
    override fun toString(): String =
        "OpenRouterSettings(model=$model, denyDataCollection=$denyDataCollection, apiKey=<hidden>)"

    companion object {
        /**
         * Default model. It accepts image input and tool calls and is among the cheapest models
         * that do, which matters because every user pays with their own key.
         */
        const val DEFAULT_MODEL = "anthropic/claude-haiku-5.5"
    }
}
