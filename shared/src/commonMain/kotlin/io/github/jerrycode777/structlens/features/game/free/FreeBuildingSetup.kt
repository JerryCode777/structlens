package io.github.jerrycode777.structlens.features.game.free

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.FreeSiteSpec
import io.github.jerrycode777.structlens.core.game.FreeSiteUse
import io.github.jerrycode777.structlens.core.game.RunPhase
import io.github.jerrycode777.structlens.core.game.freeSiteNeedText
import io.github.jerrycode777.structlens.core.game.freeSiteNeeds
import io.github.jerrycode777.structlens.core.game.freeSiteUseName
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.GameButtonKind
import io.github.jerrycode777.structlens.features.game.GameIcon
import io.github.jerrycode777.structlens.features.game.GameIconButton
import io.github.jerrycode777.structlens.features.game.GameNoticeLine
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.Mentor
import io.github.jerrycode777.structlens.features.game.PhaseMark
import io.github.jerrycode777.structlens.features.game.PhaseStrip
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.free_back_building
import io.github.jerrycode777.structlens.resources.free_bays_across
import io.github.jerrycode777.structlens.resources.free_bays_deep
import io.github.jerrycode777.structlens.resources.free_both_ways
import io.github.jerrycode777.structlens.resources.free_from_front
import io.github.jerrycode777.structlens.resources.free_from_side
import io.github.jerrycode777.structlens.resources.free_less
import io.github.jerrycode777.structlens.resources.free_more
import io.github.jerrycode777.structlens.resources.free_needs_title
import io.github.jerrycode777.structlens.resources.free_next
import io.github.jerrycode777.structlens.resources.free_off
import io.github.jerrycode777.structlens.resources.free_on
import io.github.jerrycode777.structlens.resources.free_people
import io.github.jerrycode777.structlens.resources.free_preview
import io.github.jerrycode777.structlens.resources.free_quake
import io.github.jerrycode777.structlens.resources.free_setup_senior
import io.github.jerrycode777.structlens.resources.free_setup_senior_anon
import io.github.jerrycode777.structlens.resources.free_setup_title
import io.github.jerrycode777.structlens.resources.free_size_title
import io.github.jerrycode777.structlens.resources.free_span_across
import io.github.jerrycode777.structlens.resources.free_span_deep
import io.github.jerrycode777.structlens.resources.free_start
import io.github.jerrycode777.structlens.resources.free_step_building
import io.github.jerrycode777.structlens.resources.free_step_test
import io.github.jerrycode777.structlens.resources.free_storey_height
import io.github.jerrycode777.structlens.resources.free_storeys
import io.github.jerrycode777.structlens.resources.free_strength_extreme
import io.github.jerrycode777.structlens.resources.free_strength_light
import io.github.jerrycode777.structlens.resources.free_strength_none
import io.github.jerrycode777.structlens.resources.free_strength_strong
import io.github.jerrycode777.structlens.resources.free_test_title
import io.github.jerrycode777.structlens.resources.free_use_title
import io.github.jerrycode777.structlens.resources.free_weight
import io.github.jerrycode777.structlens.resources.free_wind
import io.github.jerrycode777.structlens.resources.game_back
import org.jetbrains.compose.resources.stringResource

internal const val FREE_SETUP_TAG = "free-setup"
internal const val FREE_NEXT_TAG = "free-next"
internal const val FREE_START_TAG = "free-start"
internal const val FREE_BACK_TO_BUILDING_TAG = "free-back-to-building"
internal const val FREE_USE_TAG = "free-use-"
internal const val FREE_PEOPLE_TAG = "free-people"
internal const val FREE_WIND_TAG = "free-wind"
internal const val FREE_QUAKE_TAG = "free-quake"
internal const val FREE_NEEDS_TAG = "free-needs"
internal const val FREE_STEPPER_TAG = "free-stepper-"

/** The two steps of setting up a free building: what is built, then what the test brings. */
internal enum class FreeSetupStep { BUILDING, TEST }

/**
 * "What do you want to build?": the free site set up before it is built, in pictures. The firm's
 * senior asks; the first step chooses what the building is for and how big it is, with a small plan
 * and elevation that follow every change; the second chooses what the test brings, as the pictures of
 * its loads, and says in words what that asks of the building. The site at the bottom shows both.
 */
@Composable
internal fun FreeBuildingSetup(
    spec: FreeSiteSpec,
    onSpec: (FreeSiteSpec) -> Unit,
    step: FreeSetupStep,
    onStep: (FreeSetupStep) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
    playerName: String?,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val s = spec.normalized()
    val set: (FreeSiteSpec) -> Unit = { onSpec(it.normalized()) }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.skyTop, colors.skyBottom)))
            .testTag(FREE_SETUP_TAG),
    ) {
        val wide = maxWidth >= WIDE
        Column(Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier =
                    Modifier
                        .padding(Spacing.Sm)
                        .signboard()
                        .padding(horizontal = Spacing.Xs, vertical = Spacing.Xxs),
            ) {
                GameIconButton(stringResource(Res.string.game_back), GameIcon.BACK, onBack)
                Column(Modifier.padding(end = Spacing.Sm)) {
                    Text(
                        stringResource(
                            if (step ==
                                FreeSetupStep.BUILDING
                            ) {
                                Res.string.free_step_building
                            } else {
                                Res.string.free_step_test
                            },
                        ),
                        style = GameType.label(),
                        color = colors.signTextSoft,
                    )
                    Text(
                        stringResource(Res.string.free_setup_title),
                        style = GameType.title(),
                        color = colors.signText,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
            ) {
                val content = Modifier.widthIn(max = CONTENT).fillMaxWidth()
                SeniorLine(playerName, content)
                if (step == FreeSetupStep.BUILDING) {
                    UseCards(s.use, { set(s.copy(use = it)) }, content)
                    SizeCard(s, set, wide, content)
                } else {
                    TestCards(s, set, content)
                    NeedsCard(s, content)
                }
                SitePreview(s, content)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(Spacing.Sm),
            ) {
                if (step == FreeSetupStep.TEST) {
                    GameButton(
                        stringResource(Res.string.free_back_building),
                        { onStep(FreeSetupStep.BUILDING) },
                        Modifier.testTag(FREE_BACK_TO_BUILDING_TAG),
                    )
                    GameButton(
                        stringResource(Res.string.free_start),
                        onStart,
                        Modifier.testTag(FREE_START_TAG),
                        kind = GameButtonKind.ACTION,
                    )
                } else {
                    GameButton(
                        stringResource(Res.string.free_next),
                        { onStep(FreeSetupStep.TEST) },
                        Modifier.testTag(FREE_NEXT_TAG),
                        kind = GameButtonKind.ACTION,
                    )
                }
            }
            GameNoticeLine()
        }
    }
}

@Composable
private fun SeniorLine(
    playerName: String?,
    modifier: Modifier,
) {
    val colors = gameColors()
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.signboard().padding(Spacing.Sm),
    ) {
        Mentor()
        Text(
            if (playerName.isNullOrBlank()) {
                stringResource(Res.string.free_setup_senior_anon)
            } else {
                stringResource(Res.string.free_setup_senior, playerName)
            },
            style = GameType.body(),
            color = colors.signText,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A sign with a heading over what it holds. */
@Composable
private fun Card(
    title: String,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val colors = gameColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = modifier.signboard().padding(Spacing.Sm),
    ) {
        Text(title, style = GameType.button(), color = colors.signText, modifier = Modifier.semantics { heading() })
        content()
    }
}

/** What the building is for, as pictures to tap. */
@Composable
private fun UseCards(
    chosen: FreeSiteUse,
    onUse: (FreeSiteUse) -> Unit,
    modifier: Modifier,
) {
    Card(stringResource(Res.string.free_use_title), modifier) {
        BoxWithConstraints {
            // Five in a row where there is room; on a phone, rows of three, so every name fits.
            val perRow = if (maxWidth < USES_IN_ONE_ROW) 3 else FreeSiteUse.entries.size
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.selectableGroup()) {
                for (row in FreeSiteUse.entries.chunked(perRow)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                        for (use in row) UseTile(use, use == chosen, { onUse(use) }, Modifier.weight(1f))
                        // The last row keeps the width of a full one.
                        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** One use to choose: its picture and its name, ringed when it is the one chosen. */
@Composable
private fun UseTile(
    use: FreeSiteUse,
    here: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = gameColors()
    val language = LocalAppLanguage.current.content
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .heightIn(min = 88.dp)
                .clip(TileShape)
                .background(if (here) colors.coin.copy(alpha = CHOSEN_FILL) else Color.Transparent)
                .border(if (here) 3.dp else 1.5.dp, if (here) colors.accent else colors.signTextSoft, TileShape)
                .selectable(here, role = Role.RadioButton, onClick = onClick)
                .testTag(FREE_USE_TAG + use.name)
                .padding(Spacing.Xs),
    ) {
        Canvas(Modifier.size(USE_PICTURE).clearAndSetSemantics { }) {
            usePicture(use, colors.ink, colors.action, colors.accent)
        }
        Text(freeSiteUseName(use, language), style = GameType.label(), color = colors.signText, maxLines = 1)
    }
}

/** How big: storeys and their height, bays each way and their length, with the plan and elevation drawn. */
@Composable
private fun SizeCard(
    s: FreeSiteSpec,
    set: (FreeSiteSpec) -> Unit,
    wide: Boolean,
    modifier: Modifier,
) {
    val colors = gameColors()
    Card(stringResource(Res.string.free_size_title), modifier) {
        val steppers: @Composable (Modifier) -> Unit = { m ->
            Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.Xxs)) {
                Stepper(
                    "storeys",
                    stringResource(Res.string.free_storeys, s.storeys),
                    s.storeys > 1,
                    s.storeys < io.github.jerrycode777.structlens.core.game.BuildingLevel.MAX_STOREYS,
                    { set(s.copy(storeys = s.storeys - 1)) },
                    { set(s.copy(storeys = s.storeys + 1)) },
                )
                Stepper(
                    "height",
                    stringResource(Res.string.free_storey_height, s.storeyHeight),
                    s.storeyHeight > FreeSiteSpec.STOREY_HEIGHTS.first,
                    s.storeyHeight < FreeSiteSpec.maxStoreyHeight(s.storeys),
                    { set(s.copy(storeyHeight = s.storeyHeight - 1)) },
                    { set(s.copy(storeyHeight = s.storeyHeight + 1)) },
                )
                Stepper(
                    "bays-x",
                    stringResource(Res.string.free_bays_across, s.baysAlongX),
                    s.baysAlongX > 1,
                    s.baysAlongX < FreeSiteSpec.MAX_BAYS,
                    { set(s.copy(baysAlongX = s.baysAlongX - 1)) },
                    { set(s.copy(baysAlongX = s.baysAlongX + 1)) },
                )
                Stepper(
                    "span-x",
                    stringResource(Res.string.free_span_across, s.spanAlongX),
                    s.spanAlongX > FreeSiteSpec.SPANS.first,
                    s.spanAlongX < FreeSiteSpec.maxSpan(s.baysAlongX),
                    { set(s.copy(spanAlongX = s.spanAlongX - 1)) },
                    { set(s.copy(spanAlongX = s.spanAlongX + 1)) },
                )
                Stepper(
                    "bays-y",
                    stringResource(Res.string.free_bays_deep, s.baysAlongY),
                    s.baysAlongY > 1,
                    s.baysAlongY < FreeSiteSpec.MAX_BAYS,
                    { set(s.copy(baysAlongY = s.baysAlongY - 1)) },
                    { set(s.copy(baysAlongY = s.baysAlongY + 1)) },
                )
                Stepper(
                    "span-y",
                    stringResource(Res.string.free_span_deep, s.spanAlongY),
                    s.spanAlongY > FreeSiteSpec.SPANS.first,
                    s.spanAlongY < FreeSiteSpec.maxSpan(s.baysAlongY),
                    { set(s.copy(spanAlongY = s.spanAlongY - 1)) },
                    { set(s.copy(spanAlongY = s.spanAlongY + 1)) },
                )
            }
        }
        val pictures: @Composable (Modifier) -> Unit = { m ->
            Row(m, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Canvas(
                    Modifier.weight(1f).aspectRatio(1f).clearAndSetSemantics { },
                ) { planPicture(s, colors.ink, colors.sign) }
                Canvas(
                    Modifier.weight(1f).aspectRatio(1f).clearAndSetSemantics {
                    },
                ) { elevationPicture(s, colors.ink, colors.groundLine) }
            }
        }
        if (wide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                steppers(Modifier.weight(1f))
                pictures(Modifier.weight(1f))
            }
        } else {
            pictures(Modifier.fillMaxWidth())
            steppers(Modifier.fillMaxWidth())
        }
    }
}

/** A number with a "less" and a "more" beside it, each saying what it changes. */
@Composable
private fun Stepper(
    key: String,
    words: String,
    canLess: Boolean,
    canMore: Boolean,
    onLess: () -> Unit,
    onMore: () -> Unit,
) {
    val colors = gameColors()
    val less = stringResource(Res.string.free_less, words)
    val more = stringResource(Res.string.free_more, words)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text(words, style = GameType.body(), color = colors.signText, modifier = Modifier.weight(1f))
        GameButton(
            "−",
            onLess,
            Modifier.testTag(FREE_STEPPER_TAG + key + "-less").semantics { contentDescription = less },
            enabled = canLess,
            minWidth = STEP_BUTTON,
        )
        GameButton(
            "+",
            onMore,
            Modifier.testTag(FREE_STEPPER_TAG + key + "-more").semantics { contentDescription = more },
            enabled = canMore,
            minWidth = STEP_BUTTON,
        )
    }
}

/** What the test brings: the weight always, people on or off, wind and shaking with how hard and which way. */
@Composable
private fun TestCards(
    s: FreeSiteSpec,
    set: (FreeSiteSpec) -> Unit,
    modifier: Modifier,
) {
    val colors = gameColors()
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = colors.action,
            activeTrackColor = colors.action,
            inactiveTrackColor = colors.buttonSide,
        )
    Card(stringResource(Res.string.free_test_title), modifier) {
        val weight = stringResource(Res.string.free_weight)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            PhaseStrip(listOf(PhaseMark(RunPhase.DEAD)), 0, weight)
            Text(weight, style = GameType.body(), color = colors.signText)
        }
        val peopleWords =
            stringResource(Res.string.free_people) + ": " +
                stringResource(if (s.people) Res.string.free_on else Res.string.free_off)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(TileShape)
                    .toggleable(s.people, role = Role.Switch) { set(s.copy(people = it)) }
                    .testTag(FREE_PEOPLE_TAG),
        ) {
            PhaseStrip(listOf(PhaseMark(RunPhase.LIVE)), if (s.people) 0 else -1, peopleWords)
            Text(peopleWords, style = GameType.body(), color = colors.signText)
        }
        LoadControl(
            phase = RunPhase.WIND,
            words = stringResource(Res.string.free_wind, strengthWords(s.wind / BuildingLevels.FREE_WIND.endInclusive)),
            value = s.wind.toFloat(),
            range = BuildingLevels.FREE_WIND.start.toFloat()..BuildingLevels.FREE_WIND.endInclusive.toFloat(),
            onValue = { set(s.copy(wind = it.toDouble())) },
            along = s.windAlong,
            onAlong = { set(s.copy(windAlong = it)) },
            tag = FREE_WIND_TAG,
            sliderColors = sliderColors,
        )
        LoadControl(
            phase = RunPhase.QUAKE,
            words =
                stringResource(
                    Res.string.free_quake,
                    strengthWords(s.shake / BuildingLevels.FREE_SHAKE.endInclusive),
                ),
            value = s.shake.toFloat(),
            range = BuildingLevels.FREE_SHAKE.start.toFloat()..BuildingLevels.FREE_SHAKE.endInclusive.toFloat(),
            onValue = { set(s.copy(shake = it.toDouble())) },
            along = s.shakeAlong,
            onAlong = { set(s.copy(shakeAlong = it)) },
            tag = FREE_QUAKE_TAG,
            sliderColors = sliderColors,
        )
    }
}

@Composable
private fun strengthWords(share: Double): String =
    stringResource(
        when {
            share <= 0.0 -> Res.string.free_strength_none
            share < 1.0 / 3 -> Res.string.free_strength_light
            share < 2.0 / 3 -> Res.string.free_strength_strong
            else -> Res.string.free_strength_extreme
        },
    )

/** A sideways load: its picture, how hard (none at the left end), and the way it comes. */
@Composable
private fun LoadControl(
    phase: RunPhase,
    words: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValue: (Float) -> Unit,
    along: List<Axis>,
    onAlong: (List<Axis>) -> Unit,
    tag: String,
    sliderColors: androidx.compose.material3.SliderColors,
) {
    val colors = gameColors()
    val on = value > range.start
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs), modifier = Modifier.testTag(tag)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            PhaseStrip(listOf(PhaseMark(phase, along.singleOrNull())), if (on) 0 else -1, words)
            Text(words, style = GameType.body(), color = colors.signText)
        }
        Slider(
            value = value,
            onValueChange = onValue,
            valueRange = range,
            steps = SLIDER_STEPS,
            colors = sliderColors,
            modifier = Modifier.testTag("$tag-slider").semantics { contentDescription = words },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.selectableGroup()) {
            for ((ways, label) in listOf(
                listOf(Axis.X) to Res.string.free_from_side,
                listOf(Axis.Y) to Res.string.free_from_front,
                listOf(Axis.X, Axis.Y) to Res.string.free_both_ways,
            )) {
                val here = along.toSet() == ways.toSet()
                Text(
                    stringResource(label),
                    style = GameType.label(),
                    color = colors.signText,
                    modifier =
                        Modifier
                            .clip(TileShape)
                            .background(if (here) colors.coin.copy(alpha = CHOSEN_FILL) else Color.Transparent)
                            .border(
                                if (here) 2.5.dp else 1.dp,
                                if (here) colors.accent else colors.signTextSoft,
                                TileShape,
                            ).selectable(here, role = Role.RadioButton) { onAlong(ways) }
                            .heightIn(min = 40.dp)
                            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                )
            }
        }
    }
}

/** What this test asks of the building, in core's words, as the senior would say it. */
@Composable
private fun NeedsCard(
    s: FreeSiteSpec,
    modifier: Modifier,
) {
    val colors = gameColors()
    val language = LocalAppLanguage.current.content
    Card(stringResource(Res.string.free_needs_title), modifier.testTag(FREE_NEEDS_TAG)) {
        for (need in freeSiteNeeds(s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text("•", style = GameType.body(), color = colors.accent)
                Text(freeSiteNeedText(need, language), style = GameType.body(), color = colors.signText)
            }
        }
    }
}

/** The site: the building's outline on the ground, with the loads of its test drawn round it, and its strip. */
@Composable
private fun SitePreview(
    s: FreeSiteSpec,
    modifier: Modifier,
) {
    val colors = gameColors()
    Card(stringResource(Res.string.free_preview), modifier) {
        val marks =
            buildList {
                add(PhaseMark(RunPhase.DEAD))
                if (s.people) add(PhaseMark(RunPhase.LIVE))
                if (s.wind > 0.0) s.windAlong.forEach { add(PhaseMark(RunPhase.WIND, it)) }
                if (s.shake > 0.0) s.shakeAlong.forEach { add(PhaseMark(RunPhase.QUAKE, it)) }
            }
        PhaseStrip(marks, marks.size, stringResource(Res.string.free_preview))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(SITE_HEIGHT)
                .clip(TileShape)
                .clearAndSetSemantics { },
        ) {
            sitePicture(
                s,
                colors.skyTop,
                colors.skyBottom,
                colors.grass,
                colors.ground,
                colors.ink,
                colors.sign,
                colors.accent,
            )
        }
    }
}

private fun DrawScope.usePicture(
    use: FreeSiteUse,
    ink: Color,
    warm: Color,
    cool: Color,
) {
    val w = size.width
    val h = size.height
    val line = w * 0.05f
    // A house front: walls and a roof, and what the use puts in it.
    val left = w * 0.15f
    val right = w * 0.85f
    val top = h * 0.4f
    val bottom = h * 0.9f
    drawRect(ink, Offset(left, top), Size(right - left, bottom - top), style = Stroke(line))
    when (use) {
        FreeSiteUse.HOME -> {
            drawLine(ink, Offset(left - line, top), Offset(w / 2, h * 0.12f), line, StrokeCap.Round)
            drawLine(ink, Offset(right + line, top), Offset(w / 2, h * 0.12f), line, StrokeCap.Round)
            drawRect(warm, Offset(w * 0.42f, h * 0.62f), Size(w * 0.16f, bottom - h * 0.62f))
        }

        FreeSiteUse.SHOP -> {
            for (k in 0 until 4) {
                drawRect(
                    if (k % 2 == 0) warm else cool,
                    Offset(left + (right - left) * k / 4f, h * 0.22f),
                    Size((right - left) / 4f, top - h * 0.22f),
                )
            }
            drawRect(cool.copy(alpha = 0.4f), Offset(w * 0.25f, h * 0.55f), Size(w * 0.5f, h * 0.2f))
        }

        FreeSiteUse.LIBRARY -> {
            drawLine(ink, Offset(left, top), Offset(right, top - h * 0.08f), line, StrokeCap.Round)
            val colours = listOf(warm, cool, ink, warm, cool)
            for (k in colours.indices) {
                drawRect(colours[k], Offset(w * 0.22f + k * w * 0.11f, h * 0.55f), Size(w * 0.08f, h * 0.3f))
            }
        }

        FreeSiteUse.OFFICE -> {
            for (row in 0 until 2) {
                for (col in 0 until 3) {
                    drawRect(
                        cool,
                        Offset(w * 0.22f + col * w * 0.2f, h * 0.48f + row * h * 0.2f),
                        Size(w * 0.14f, h * 0.12f),
                    )
                }
            }
            drawRect(ink, Offset(left, h * 0.22f), Size(right - left, top - h * 0.22f), style = Stroke(line))
        }

        FreeSiteUse.HALL -> {
            drawArc(
                ink,
                180f,
                180f,
                false,
                Offset(left, h * 0.18f),
                Size(right - left, h * 0.44f),
                style = Stroke(line),
            )
            for (k in 0 until 5) drawCircle(warm, w * 0.05f, Offset(w * 0.25f + k * w * 0.125f, h * 0.78f))
        }
    }
}

/** The plan as seen from above: its bays, to scale, with a dot on every crossing. */
private fun DrawScope.planPicture(
    s: FreeSiteSpec,
    ink: Color,
    paper: Color,
) {
    val grid = s.grid
    val across = grid.xs.last().toFloat()
    val deep = grid.ys.last().toFloat()
    val unit = minOf(size.width * 0.86f / across, size.height * 0.86f / deep)
    val origin = Offset((size.width - across * unit) / 2, (size.height + deep * unit) / 2)

    fun at(
        x: Int,
        y: Int,
    ) = Offset(origin.x + x * unit, origin.y - y * unit)
    drawRect(paper, at(0, grid.ys.last()), Size(across * unit, deep * unit))
    for (x in grid.xs) drawLine(ink, at(x, 0), at(x, grid.ys.last()), 2.dp.toPx(), StrokeCap.Round)
    for (y in grid.ys) drawLine(ink, at(0, y), at(grid.xs.last(), y), 2.dp.toPx(), StrokeCap.Round)
    for (x in grid.xs) for (y in grid.ys) drawCircle(ink, 3.5.dp.toPx(), at(x, y))
}

/** The building from the front: a column on every line and a floor at every storey. */
private fun DrawScope.elevationPicture(
    s: FreeSiteSpec,
    ink: Color,
    ground: Color,
) {
    val grid = s.grid
    val across = grid.xs.last().toFloat()
    val tall = grid.heightOf(grid.levels).toFloat()
    val unit = minOf(size.width * 0.86f / across, size.height * 0.8f / tall)
    val baseY = size.height * 0.92f
    val left = (size.width - across * unit) / 2
    drawLine(ground, Offset(0f, baseY), Offset(size.width, baseY), 3.dp.toPx())
    for (x in grid.xs) {
        drawLine(
            ink,
            Offset(left + x * unit, baseY),
            Offset(left + x * unit, baseY - tall * unit),
            2.dp.toPx(),
        )
    }
    for (k in 1..grid.levels) {
        val y = baseY - grid.heightOf(k) * unit
        drawLine(ink, Offset(left, y), Offset(left + across * unit, y), 3.dp.toPx(), StrokeCap.Round)
    }
}

/** The site: sky, ground, the building's front, and the test drawn round it. */
private fun DrawScope.sitePicture(
    s: FreeSiteSpec,
    skyTop: Color,
    skyBottom: Color,
    grass: Color,
    ground: Color,
    ink: Color,
    sign: Color,
    accent: Color,
) {
    val baseY = size.height * 0.78f
    drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom)), Offset.Zero, Size(size.width, baseY))
    drawRect(grass, Offset(0f, baseY), Size(size.width, size.height * 0.04f))
    drawRect(ground, Offset(0f, baseY + size.height * 0.04f), Size(size.width, size.height))
    val grid = s.grid
    val across = grid.xs.last().toFloat()
    val tall = grid.heightOf(grid.levels).toFloat()
    val unit = minOf(size.width * 0.5f / across, size.height * 0.66f / tall)
    val left = (size.width - across * unit) / 2
    val top = baseY - tall * unit
    drawRect(sign, Offset(left, top), Size(across * unit, tall * unit))
    for (x in grid.xs) drawLine(ink, Offset(left + x * unit, baseY), Offset(left + x * unit, top), 2.dp.toPx())
    for (k in 1..grid.levels) {
        val y = baseY - grid.heightOf(k) * unit
        drawLine(ink, Offset(left, y), Offset(left + across * unit, y), 3.dp.toPx(), StrokeCap.Round)
    }
    val line = 3.dp.toPx()
    if (s.wind > 0.0) {
        // Arrows of wind from the left, more of them the harder it blows.
        val count = 1 + (s.wind / BuildingLevels.FREE_WIND.endInclusive * 3).toInt().coerceAtMost(3)
        for (k in 0 until count) {
            val y = top + (baseY - top) * (k + 1) / (count + 1)
            val end = Offset(left - 10.dp.toPx(), y)
            drawLine(accent, Offset(left - 60.dp.toPx(), y), end, line, StrokeCap.Round)
            drawLine(accent, end, end + Offset(-8.dp.toPx(), -6.dp.toPx()), line, StrokeCap.Round)
            drawLine(accent, end, end + Offset(-8.dp.toPx(), 6.dp.toPx()), line, StrokeCap.Round)
        }
    }
    if (s.shake > 0.0) {
        // A zigzag under the ground, taller the harder it shakes.
        val amp = (4 + 10 * s.shake / BuildingLevels.FREE_SHAKE.endInclusive).dp.toPx()
        val y = baseY + size.height * 0.12f
        var x = size.width * 0.1f
        var up = true
        while (x < size.width * 0.9f) {
            val next = x + 12.dp.toPx()
            drawLine(ink, Offset(x, y + if (up) -amp else amp), Offset(next, y + if (up) amp else -amp), 2.dp.toPx())
            x = next
            up = !up
        }
    }
    if (s.people) {
        for (k in 1..grid.levels) {
            val y = baseY - grid.heightOf(k - 1) * unit - 6.dp.toPx()
            for (p in 0 until 3) drawCircle(ink, 3.dp.toPx(), Offset(left + across * unit * (p + 1) / 4, y))
        }
    }
}

private val TileShape = RoundedCornerShape(12.dp)
private val WIDE: Dp = 600.dp
private val USES_IN_ONE_ROW: Dp = 460.dp
private val CONTENT: Dp = 720.dp
private val USE_PICTURE: Dp = 44.dp
private val STEP_BUTTON: Dp = 48.dp
private val SITE_HEIGHT: Dp = 160.dp
private const val CHOSEN_FILL = 0.35f
private const val SLIDER_STEPS = 9
