package io.github.jerrycode777.structlens.features.settings

import io.github.jerrycode777.structlens.core.agent.AgentFailure
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.failure_demo_busy
import io.github.jerrycode777.structlens.resources.failure_demo_closed
import org.jetbrains.compose.resources.StringResource

/**
 * What a screen says when the contest demo access refused a request: it is closed, or this device
 * asked too often. Null for every other failure, which each screen words in its own way.
 */
internal fun AgentFailure.demoAccessMessage(): StringResource? =
    when (this) {
        AgentFailure.DEMO_CLOSED -> Res.string.failure_demo_closed
        AgentFailure.DEMO_BUSY -> Res.string.failure_demo_busy
        else -> null
    }
