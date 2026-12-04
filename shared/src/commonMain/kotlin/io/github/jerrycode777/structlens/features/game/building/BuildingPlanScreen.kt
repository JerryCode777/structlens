package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingEdit
import io.github.jerrycode777.structlens.core.game.BuildingGap
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.CommissionText
import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.SlabType
import io.github.jerrycode777.structlens.core.game.buildingGapSentence
import io.github.jerrycode777.structlens.core.game.buildingGapsOf
import io.github.jerrycode777.structlens.core.game.buildingRunSentence
import io.github.jerrycode777.structlens.core.game.costIn
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.core.game.twistSentence
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.ButtonShape
import io.github.jerrycode777.structlens.features.game.ClientDialogue
import io.github.jerrycode777.structlens.features.game.ClientReaction
import io.github.jerrycode777.structlens.features.game.GAME_WHY_TAG
import io.github.jerrycode777.structlens.features.game.GameButton
import io.github.jerrycode777.structlens.features.game.GameButtonKind
import io.github.jerrycode777.structlens.features.game.GameColors
import io.github.jerrycode777.structlens.features.game.GameIcon
import io.github.jerrycode777.structlens.features.game.GameIconButton
import io.github.jerrycode777.structlens.features.game.GameNoticeLine
import io.github.jerrycode777.structlens.features.game.GameType
import io.github.jerrycode777.structlens.features.game.HudTheme
import io.github.jerrycode777.structlens.features.game.LearnedRibbon
import io.github.jerrycode777.structlens.features.game.Mentor
import io.github.jerrycode777.structlens.features.game.NoteCard
import io.github.jerrycode777.structlens.features.game.PriceTag
import io.github.jerrycode777.structlens.features.game.Stars
import io.github.jerrycode777.structlens.features.game.TestButton
import io.github.jerrycode777.structlens.features.game.ToolButton
import io.github.jerrycode777.structlens.features.game.gameColors
import io.github.jerrycode777.structlens.features.game.label
import io.github.jerrycode777.structlens.features.game.partSign
import io.github.jerrycode777.structlens.features.game.sentence
import io.github.jerrycode777.structlens.features.game.signboard
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.board_redo
import io.github.jerrycode777.structlens.resources.board_undo
import io.github.jerrycode777.structlens.resources.game_back
import io.github.jerrycode777.structlens.resources.game_building_beam_from
import io.github.jerrycode777.structlens.resources.game_building_plan_description
import io.github.jerrycode777.structlens.resources.game_building_plan_hint
import io.github.jerrycode777.structlens.resources.game_building_slab_thick
import io.github.jerrycode777.structlens.resources.game_building_slab_thin
import io.github.jerrycode777.structlens.resources.game_building_storey
import io.github.jerrycode777.structlens.resources.game_building_storey_ground
import io.github.jerrycode777.structlens.resources.game_building_storeys
import io.github.jerrycode777.structlens.resources.game_hint_title
import io.github.jerrycode777.structlens.resources.game_keep_building
import io.github.jerrycode777.structlens.resources.game_next
import io.github.jerrycode777.structlens.resources.game_price
import io.github.jerrycode777.structlens.resources.game_result_collapses
import io.github.jerrycode777.structlens.resources.game_result_stands
import io.github.jerrycode777.structlens.resources.game_result_sways
import io.github.jerrycode777.structlens.resources.game_test
import io.github.jerrycode777.structlens.resources.game_tool_build
import io.github.jerrycode777.structlens.resources.game_tool_remove
import io.github.jerrycode777.structlens.resources.game_why
import io.github.jerrycode777.structlens.resources.game_why_close
import org.jetbrains.compose.resources.stringResource

internal const val BUILDING_STATUS_TAG = "building-status"
internal const val BUILDING_STOREY_TAG = "building-storey-"
internal const val BUILDING_RESULT_TAG = "building-result"

/**
 * A building level seen in plan, one storey at a time: the client's job first, then the storey
 * picker at the side, the tray of parts below, the coins spent at the top, and Test. Every part goes
 * through core's checks; Test runs core's solver on the press and tells its outcome in core's words,
 * with the client's reaction and, on a scored level, its stars. [onResult] hears every outcome, for
 * the progress to record; [coach] waits behind "Why?" on the result.
 */
@Composable
internal fun BuildingPlanScreen(
    level: BuildingLevel,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    brief: String? = null,
    lesson: String? = null,
    hint: String? = null,
    onResult: (BuildingRun) -> Unit = {},
    onNext: (() -> Unit)? = null,
    coach: (@Composable (BuildingBuild, BuildingRun, (Set<String>) -> Unit) -> Unit)? = null,
    initialBuild: BuildingBuild = BuildingBuild(),
    reducedMotion: Boolean = false,
    playerName: String? = null,
) {
    val colors = gameColors()
    var build by remember(level.id) { mutableStateOf(initialBuild) }
    var undone by remember(level.id) { mutableStateOf(listOf<BuildingBuild>()) }
    var redone by remember(level.id) { mutableStateOf(listOf<BuildingBuild>()) }
    var storey by remember(level.id) { mutableStateOf(0) }
    var tool by remember(level.id) { mutableStateOf(firstTool(level)) }
    var anchor by remember(level.id) { mutableStateOf<PlanNode?>(null) }
    var selected by remember(level.id) { mutableStateOf<String?>(null) }
    var refusal by remember(level.id) { mutableStateOf<EditRefusal?>(null) }
    // The marks of what is missing show once the player has asked for a test, and follow the build after.
    var asked by remember(level.id) { mutableStateOf(false) }
    var run by remember(level.id) { mutableStateOf<BuildingRun?>(null) }
    val language = LocalAppLanguage.current.content
    // The client's job, read before building, as on the elevation levels.
    val story = remember(level.id, language, playerName) { GameStory.commission(level.id)?.text(language, playerName) }
    var taken by remember(level.id) { mutableStateOf(story == null) }
    // Parts the coach points at, lit on the plan.
    var lit by remember(level.id) { mutableStateOf(emptySet<String>()) }

    fun commit(next: BuildingBuild) {
        undone = undone + build
        redone = emptyList()
        build = next
        run = null
        lit = emptySet()
    }

    fun tryEdits(edits: List<BuildingEdit>) {
        val (next, why) = applyAll(level, build, edits)
        refusal = why
        if (next != null) commit(next)
    }
    val parts = level.given + build.parts
    val gaps: List<BuildingGap> = if (asked) remember(level, build) { buildingGapsOf(level, build) } else emptyList()
    val places = remember(level, build, tool, storey) { placesFor(level, build, tool, storey) }
    val beamTool = tool as? PlanTool.Beam
    val ends =
        remember(level, build, anchor, storey, beamTool) {
            if (anchor != null &&
                beamTool != null
            ) {
                beamEndsFrom(level, build, anchor!!, storey, beamTool.type)
            } else {
                emptyList()
            }
        }
    val cost = build.costIn(level.grid)

    HudTheme {
        BoxWithConstraints(modifier.fillMaxSize().background(colors.grass)) {
            val narrow = maxWidth < NARROW
            val storeyName = storeyName(storey)
            Column(Modifier.fillMaxSize()) {
                // The sign at the top: the way back, the name, the coins spent; undo and redo at the right.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.Start),
                    modifier = Modifier.fillMaxWidth().padding(Spacing.Sm),
                ) {
                    // The sign takes what the undo and redo leave, and they stay at the right.
                    Box(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                            modifier =
                                Modifier
                                    .signboard()
                                    .padding(horizontal = Spacing.Xs, vertical = Spacing.Xxs),
                        ) {
                            GameIconButton(stringResource(Res.string.game_back), GameIcon.BACK, onBack)
                            // On a phone the coins go under the name, so neither is cut.
                            Column(Modifier.weight(1f, fill = false)) {
                                Text(
                                    title,
                                    style = GameType.title(),
                                    color = colors.signText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (narrow) PriceTag("$cost / ${level.budget}", style = GameType.number(), coin = 16.dp)
                            }
                            if (!narrow) PriceTag("$cost / ${level.budget}", style = GameType.number(), coin = 18.dp)
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                        modifier = Modifier.signboard().padding(Spacing.Xxs),
                    ) {
                        GameIconButton(stringResource(Res.string.board_undo), GameIcon.UNDO, {
                            redone = listOf(build) + redone
                            build = undone.last()
                            undone = undone.dropLast(1)
                            refusal = null
                        }, undone.isNotEmpty())
                        GameIconButton(stringResource(Res.string.board_redo), GameIcon.REDO, {
                            undone = undone + build
                            build = redone.first()
                            redone = redone.drop(1)
                            refusal = null
                        }, redone.isNotEmpty())
                    }
                }
                // The plan, with the storeys beside it, and the outcome of a test over it until the player builds on.
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Row(Modifier.fillMaxSize()) {
                        PlanStage(
                            level = level,
                            parts = parts,
                            storey = storey,
                            tool = tool,
                            places = places,
                            anchor = anchor,
                            beamEnds = ends,
                            selected = selected,
                            lit = lit,
                            gaps = gaps,
                            description =
                                stringResource(
                                    Res.string.game_building_plan_description,
                                    storeyName,
                                    parts.count { it.isOnStorey(storey) },
                                ),
                            still = reducedMotion,
                            onTap = { target ->
                                val there = partAt(parts, target, storey)
                                when {
                                    tool == PlanTool.Remove -> {
                                        if (there != null) {
                                            tryEdits(listOf(BuildingEdit.Remove(there.id)))
                                            if (refusal == null && selected == there.id) selected = null
                                        }
                                    }

                                    tool is PlanTool.Beam && target is PlanTarget.Node -> {
                                        val start = anchor
                                        when {
                                            start == null -> {
                                                anchor = target.at
                                                refusal = null
                                            }

                                            start == target.at -> {
                                                anchor = null
                                            }

                                            else -> {
                                                val beams =
                                                    beamsBetween(
                                                        start,
                                                        target.at,
                                                        ceilingOf(storey),
                                                        (tool as PlanTool.Beam).type,
                                                    )
                                                if (beams.isEmpty()) {
                                                    anchor = target.at
                                                } else {
                                                    tryEdits(beams.map { BuildingEdit.Add(it) })
                                                    if (refusal == null) anchor = null
                                                }
                                            }
                                        }
                                    }

                                    // A part already there is chosen, not built over.
                                    there != null &&
                                        partFor(tool, target, storey)?.let { it::class == there::class } == true -> {
                                        selected = if (selected == there.id) null else there.id
                                        refusal = null
                                    }

                                    else -> {
                                        partFor(tool, target, storey)?.let { tryEdits(listOf(BuildingEdit.Add(it))) }
                                    }
                                }
                            },
                            onBeam = { a, b ->
                                val type = (tool as? PlanTool.Beam)?.type ?: return@PlanStage
                                tryEdits(beamsBetween(a, b, ceilingOf(storey), type).map { BuildingEdit.Add(it) })
                                anchor = null
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            colors = colors,
                        )
                        StoreyPicker(
                            storeys = level.grid.levels,
                            storey = storey,
                            onStorey = {
                                storey = it
                                anchor = null
                                selected = null
                            },
                            modifier = Modifier.align(Alignment.CenterVertically).padding(Spacing.Sm),
                        )
                    }
                    if (!taken && story != null) {
                        // On a short screen the job scrolls, so its button is always reachable.
                        Box(
                            Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()).padding(Spacing.Md),
                        ) {
                            ClientDialogue(story, level.id, { taken = true })
                        }
                    }
                    run?.takeIf { it.outcome != RunOutcome.NOT_READY }?.let { done ->
                        ResultCard(
                            run = done,
                            words = buildingRunSentence(level, build, done, language),
                            twists = done.twist.map { twistSentence(it, language) },
                            budget = level.budget,
                            scored = level.scored,
                            story = story,
                            seed = level.id,
                            lesson = lesson,
                            hint = hint,
                            onNext = onNext,
                            pop = !reducedMotion,
                            coach = coach?.let { slot -> { slot(build, done) { lit = it } } },
                            onKeepBuilding = {
                                run = null
                                lit = emptySet()
                            },
                            // Beside the storeys, never over them.
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = Spacing.Sm, end = PICKER_ROOM),
                        )
                    }
                }
                // What is going on, the tray, and Test, under the plan and never over it.
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    modifier =
                        Modifier.fillMaxWidth().padding(
                            start = Spacing.Sm,
                            end = Spacing.Sm,
                            bottom = Spacing.Xs,
                        ),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
                        modifier = Modifier.weight(1f),
                    ) {
                        val words =
                            when {
                                refusal != null -> refusal!!.sentence(kindOf(tool))

                                gaps.isNotEmpty() -> buildingGapSentence(gaps.first(), level, build, language)

                                anchor != null -> stringResource(Res.string.game_building_beam_from)

                                // Before anything is built, the goal of the level; then how to build.
                                brief != null && build.parts.isEmpty() && !asked -> brief

                                else -> stringResource(Res.string.game_building_plan_hint)
                            }
                        Text(
                            words,
                            style = GameType.body(),
                            color = if (refusal != null) colors.refused else colors.signText,
                            modifier =
                                Modifier
                                    .widthIn(max = STATUS_WIDTH)
                                    .testTag(BUILDING_STATUS_TAG)
                                    .signboard()
                                    .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
                        )
                        PlanToolRow(level, tool, cost, narrow) {
                            tool = it
                            anchor = null
                            refusal = null
                        }
                    }
                    TestButton(
                        stringResource(Res.string.game_test),
                        enabled = true,
                        onClick = {
                            asked = true
                            refusal = null
                            // Core's solver runs here, on the press, never while building.
                            val tested = simulateBuilding(level, build)
                            run = tested
                            if (tested.outcome != RunOutcome.NOT_READY) onResult(tested)
                        },
                        big = !narrow,
                    )
                }
                GameNoticeLine()
            }
        }
    }
}

/** The storeys on a column of chips, the top one highest, the ground at the bottom. */
@Composable
private fun StoreyPicker(
    storeys: Int,
    storey: Int,
    onStorey: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier = modifier.signboard().selectableGroup().padding(Spacing.Xs),
    ) {
        Text(stringResource(Res.string.game_building_storeys), style = GameType.label(), color = colors.signTextSoft)
        for (s in (0 until storeys).reversed()) {
            val on = s == storey
            val name = storeyName(s)
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(CHIP)
                        .background(if (on) colors.action else colors.button, ButtonShape)
                        .border(if (on) 2.5.dp else 1.5.dp, colors.ink, ButtonShape)
                        .testTag(BUILDING_STOREY_TAG + s)
                        .semantics { contentDescription = name }
                        .selectable(selected = on, role = Role.RadioButton) { onStorey(s) },
            ) {
                Text(
                    if (s ==
                        0
                    ) {
                        "0"
                    } else {
                        "$s"
                    },
                    style = GameType.button(),
                    color = if (on) colors.actionText else colors.signText,
                )
            }
        }
    }
}

@Composable
private fun storeyName(storey: Int): String =
    if (storey ==
        0
    ) {
        stringResource(Res.string.game_building_storey_ground)
    } else {
        stringResource(Res.string.game_building_storey, storey)
    }

/** The tray: the columns, beams, wall and slabs the level offers, and the tool that takes parts away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanToolRow(
    level: BuildingLevel,
    tool: PlanTool,
    spent: Int,
    narrow: Boolean,
    onTool: (PlanTool) -> Unit,
) {
    val colors = gameColors()
    val left = level.budget - spent
    val tools =
        level.typesOf(PartKind.COLUMN).map { PlanTool.Column(it) } +
            level.typesOf(PartKind.BEAM).map { PlanTool.Beam(it) } +
            listOfNotNull(PlanTool.Wall.takeIf { PartType.WALL in level.allowed }) +
            SlabType.entries.filter { it in level.slabs }.map { PlanTool.Slab(it) }
    val pieces: @Composable (Dp) -> Unit = { width ->
        for (each in tools) {
            val name = each.name()
            val unit = each.unitPrice()
            ToolButton(
                name = name,
                price = unit.toString(),
                description =
                    stringResource(Res.string.game_tool_build, name) + ". " +
                        stringResource(Res.string.game_price, unit),
                selected = tool == each,
                width = width,
                roomy = true,
                onClick = { onTool(each) },
                dear = unit > left,
            ) { toolSign(each, colors) }
        }
        val remove = stringResource(Res.string.game_tool_remove)
        ToolButton(remove, null, remove, tool == PlanTool.Remove, width, true, { onTool(PlanTool.Remove) }) {
            val inset = size.minDimension * 0.2f
            val far = Offset(size.width - inset, size.height - inset)
            drawLine(colors.refused, Offset(inset, inset), far, size.minDimension * 0.12f, StrokeCap.Round)
            drawLine(
                colors.refused,
                Offset(far.x, inset),
                Offset(inset, far.y),
                size.minDimension * 0.12f,
                StrokeCap.Round,
            )
        }
    }
    if (narrow) {
        // On a phone every piece is on the tray at once, in two rows.
        BoxWithConstraints(Modifier.fillMaxWidth().signboard().padding(Spacing.Xs)) {
            val perRow = (tools.size + 2) / 2
            val width = (maxWidth - Spacing.Xxs * (perRow - 1)) / perRow - 1.dp
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                maxItemsInEachRow = perRow,
                modifier = Modifier.selectableGroup(),
            ) { pieces(width) }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .signboard()
                    .horizontalScroll(
                        rememberScrollState(),
                    ).selectableGroup()
                    .padding(Spacing.Xs),
        ) { pieces(TOOL) }
    }
}

@Composable
private fun PlanTool.name(): String =
    when (this) {
        is PlanTool.Column -> {
            type.label()
        }

        is PlanTool.Beam -> {
            type.label()
        }

        PlanTool.Wall -> {
            PartType.WALL.label()
        }

        is PlanTool.Slab -> {
            stringResource(
                if (type ==
                    SlabType.THIN_SLAB
                ) {
                    Res.string.game_building_slab_thin
                } else {
                    Res.string.game_building_slab_thick
                },
            )
        }

        PlanTool.Remove -> {
            stringResource(Res.string.game_tool_remove)
        }
    }

private fun PlanTool.unitPrice(): Int =
    when (this) {
        is PlanTool.Column -> type.costPerUnit
        is PlanTool.Beam -> type.costPerUnit
        PlanTool.Wall -> PartType.WALL.costPerUnit
        is PlanTool.Slab -> type.costPerCell
        PlanTool.Remove -> 0
    }

private fun kindOf(tool: PlanTool): PartKind? =
    when (tool) {
        is PlanTool.Column -> PartKind.COLUMN
        is PlanTool.Beam -> PartKind.BEAM
        PlanTool.Wall -> PartKind.WALL
        is PlanTool.Slab, PlanTool.Remove -> null
    }

private fun DrawScope.toolSign(
    tool: PlanTool,
    colors: GameColors,
) {
    when (tool) {
        is PlanTool.Column -> {
            partSign(tool.type, colors)
        }

        is PlanTool.Beam -> {
            partSign(tool.type, colors)
        }

        PlanTool.Wall -> {
            partSign(PartType.WALL, colors)
        }

        is PlanTool.Slab -> {
            // A slab seen from above, thicker for the thick one, with its arrows.
            val inset = size.minDimension * 0.12f
            val drop = size.minDimension * if (tool.type == SlabType.THICK_SLAB) 0.14f else 0.07f
            val side = Size(size.width - inset * 2, size.height - inset * 2 - drop)
            drawRect(colors.ink, Offset(inset, inset + drop), side)
            drawRect(colors.slab, Offset(inset, inset), side)
            drawRect(
                colors.ink,
                Offset(inset, inset),
                side,
                style =
                    androidx.compose.ui.graphics.drawscope
                        .Stroke(1.5f),
            )
            val mid = Offset(size.width / 2, inset + side.height / 2)
            drawLine(
                colors.ink.copy(alpha = 0.6f),
                mid - Offset(side.width / 3, 0f),
                mid + Offset(side.width / 3, 0f),
                1.5f,
            )
        }

        PlanTool.Remove -> {
            Unit
        }
    }
}

private fun firstTool(level: BuildingLevel): PlanTool =
    level.typesOf(PartKind.COLUMN).firstOrNull()?.let { PlanTool.Column(it) }
        ?: level.typesOf(PartKind.BEAM).firstOrNull()?.let { PlanTool.Beam(it) }
        ?: PlanTool.Remove

private val NARROW = 600.dp
private val TOOL = 82.dp
private val CHIP = 44.dp
private val STATUS_WIDTH = 520.dp

/**
 * The outcome of a test, as a game tells it: a banner, the client's reaction (or core's sentence
 * where there is no client), the stars of a scored level, any twist core noticed, what the level
 * showed, and big buttons. Core's sentence, the hint and the coach wait behind "Why?".
 */
@Composable
private fun ResultCard(
    run: BuildingRun,
    words: String,
    twists: List<String>,
    budget: Int,
    scored: Boolean,
    story: CommissionText?,
    seed: String,
    lesson: String?,
    hint: String?,
    onNext: (() -> Unit)?,
    pop: Boolean,
    coach: (@Composable () -> Unit)?,
    onKeepBuilding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val won = run.outcome == RunOutcome.STANDS
    var why by remember(run) { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            modifier
                .widthIn(max = RESULT_WIDTH)
                .testTag(BUILDING_RESULT_TAG)
                .signboard()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.Md),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(ButtonShape)
                    .background(if (won) colors.coin else colors.ink)
                    .padding(vertical = Spacing.Xs),
        ) {
            Text(
                stringResource(
                    when (run.outcome) {
                        RunOutcome.STANDS -> Res.string.game_result_stands
                        RunOutcome.SWAYS_TOO_FAR -> Res.string.game_result_sways
                        RunOutcome.COLLAPSES, RunOutcome.NOT_READY -> Res.string.game_result_collapses
                    },
                ),
                style = GameType.title(),
                color = if (won) colors.signText else colors.sign,
            )
        }
        if (story !=
            null
        ) {
            ClientReaction(story, seed, stood = won)
        } else {
            Text(words, style = GameType.body(), color = colors.signText)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (won && scored) Stars(run.stars, size = 36.dp, pop = pop)
            PriceTag("${run.cost} / $budget", color = colors.signTextSoft)
        }
        // A twist is only ever told, never tested: core's own words, next to the result.
        for (twist in twists) Text(twist, style = GameType.label(), color = colors.signTextSoft)
        if (won && lesson != null) LearnedRibbon(lesson)
        if (won && onNext != null) {
            GameButton(stringResource(Res.string.game_next), onNext, Modifier.fillMaxWidth(), GameButtonKind.ACTION)
        } else {
            GameButton(
                stringResource(Res.string.game_keep_building),
                onKeepBuilding,
                Modifier.fillMaxWidth(),
                GameButtonKind.ACTION,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            GameButton(
                stringResource(if (why) Res.string.game_why_close else Res.string.game_why),
                { why = !why },
                Modifier.weight(1f).testTag(GAME_WHY_TAG),
            )
            if (won && onNext != null) {
                GameButton(stringResource(Res.string.game_keep_building), onKeepBuilding, Modifier.weight(1f))
            }
        }
        if (why) {
            if (story != null) Text(words, style = GameType.body(), color = colors.signText)
            if (!won && hint != null) NoteCard(stringResource(Res.string.game_hint_title), hint)
            if (coach != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    Mentor()
                    Column(Modifier.weight(1f)) { coach() }
                }
            }
        }
    }
}

private val RESULT_WIDTH = 340.dp
private val PICKER_ROOM = 76.dp
