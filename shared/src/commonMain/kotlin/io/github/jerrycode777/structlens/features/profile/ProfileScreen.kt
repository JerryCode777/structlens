package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.answerTo
import io.github.jerrycode777.structlens.core.assessment.contextQuestionsFor
import io.github.jerrycode777.structlens.core.assessment.withAnswer
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingProfile.Companion.STOREYS_RANGE
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.Country
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.NumberStepper
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SegmentedAnswer
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.drawings.DrawingsEntryCard
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.location.LocationPicker
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.answer_unknown
import io.github.jerrycode777.structlens.resources.assessment_delete
import io.github.jerrycode777.structlens.resources.assessment_delete_busy
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.examples_show
import io.github.jerrycode777.structlens.resources.history_title
import io.github.jerrycode777.structlens.resources.inspection_demo_read_only
import io.github.jerrycode777.structlens.resources.location_suggest
import io.github.jerrycode777.structlens.resources.location_suggest_yes
import io.github.jerrycode777.structlens.resources.profile_busy
import io.github.jerrycode777.structlens.resources.profile_continue
import io.github.jerrycode777.structlens.resources.profile_foundation_unknown
import io.github.jerrycode777.structlens.resources.profile_name
import io.github.jerrycode777.structlens.resources.profile_q_engineer
import io.github.jerrycode777.structlens.resources.profile_q_expansion
import io.github.jerrycode777.structlens.resources.profile_q_foundation
import io.github.jerrycode777.structlens.resources.profile_q_material
import io.github.jerrycode777.structlens.resources.profile_q_open_ground
import io.github.jerrycode777.structlens.resources.profile_q_storeys
import io.github.jerrycode777.structlens.resources.profile_storey_less
import io.github.jerrycode777.structlens.resources.profile_storey_more
import io.github.jerrycode777.structlens.resources.profile_subtitle
import io.github.jerrycode777.structlens.resources.profile_title
import io.github.jerrycode777.structlens.resources.profile_where
import io.github.jerrycode777.structlens.resources.quick_place_choose
import io.github.jerrycode777.structlens.resources.roof_flat
import io.github.jerrycode777.structlens.resources.roof_note
import io.github.jerrycode777.structlens.resources.roof_question
import io.github.jerrycode777.structlens.resources.roof_sloped
import io.github.jerrycode777.structlens.resources.roof_unknown
import io.github.jerrycode777.structlens.resources.step_profile
import io.github.jerrycode777.structlens.resources.storeys_alike_question
import org.jetbrains.compose.resources.stringResource

/** Longest name kept for a building; it is shown on one or two lines everywhere. */
private const val MAX_TITLE_LENGTH = 80

/** Wide enough for the place picker to put its map and its list side by side on a tablet. */
private val FormMaxWidth = 680.dp

/** From this width of the form's own area on, the questions stand in two columns. */
private val TwoColumnMinWidth = 960.dp
private val TwoColumnMaxWidth = 1240.dp
private val QuestionGap = 22.dp

/** Below this window height the save button scrolls with the form instead of staying fixed. */
private val MinHeightForPinnedSave = 480.dp

/** Materials offered in the form; the rarer ones can still be recorded by the interview. */
private val MATERIAL_CHOICES =
    listOf(
        ConstructionMaterial.CONFINED_MASONRY,
        ConstructionMaterial.REINFORCED_CONCRETE,
        ConstructionMaterial.ADOBE,
        ConstructionMaterial.TIMBER,
        ConstructionMaterial.STEEL,
        ConstructionMaterial.UNKNOWN,
    )

/**
 * Building profile form. Every question accepts "Not sure", which is stored as unknown.
 *
 * The form is stateless: [draft] lives in the caller so it survives a language switch, which
 * recreates the whole screen.
 *
 * The questions scroll; the button that saves stays at the bottom of the window, so it is in reach
 * however long the form gets. Optional sections are closed until opened ([openSections]).
 *
 * @param readOnly true while an analysis of this assessment is running; nothing can be changed or saved.
 * @param onOpenPlan opens the floor plan sketch; null while the assessment does not exist yet.
 * @param onOpenDrawings opens the building's drawings; null while the assessment does not exist yet.
 * @param onDelete asks to delete this assessment; null while it does not exist yet.
 * @param saveLabel what the button that saves says: where saving leads next.
 * @param isExample true for a built-in example: its answers are shown, and nothing can be saved.
 * @param framed true when the step bar of the path stands above the form and is its header.
 * @param suggestedCountry the country of the device's region, offered while no place is declared.
 */
@Composable
fun ProfileScreen(
    draft: BuildingAssessment,
    wide: Boolean,
    onDraftChange: (BuildingAssessment) -> Unit,
    onBack: () -> Unit,
    onSave: (BuildingAssessment) -> Unit,
    readOnly: Boolean = false,
    openSections: Set<ProfileSection> = emptySet(),
    onToggleSection: (ProfileSection) -> Unit = {},
    onOpenPlan: (() -> Unit)? = null,
    hasPlan: Boolean = false,
    onOpenDrawings: (() -> Unit)? = null,
    drawingSheets: Int = 0,
    onDelete: (() -> Unit)? = null,
    saveLabel: String = stringResource(Res.string.profile_continue),
    isExample: Boolean = false,
    framed: Boolean = false,
    suggestedCountry: Country? = null,
) {
    val profile = draft.profile
    // While an analysis of this assessment runs, nothing here changes: its result is about to be saved.
    val onDraftChange: (BuildingAssessment) -> Unit = { if (!readOnly) onDraftChange(it) }

    fun update(change: BuildingProfile.() -> BuildingProfile) = onDraftChange(draft.copy(profile = profile.change()))

    val save = { onSave(draft.copy(title = draft.title.trim(), profile = profile.normalized())) }
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        // In a short window (a phone on its side, or with the keyboard open) a fixed button would
        // take too much of the room left for the questions, so there it ends the form instead.
        val pinSave = maxHeight >= MinHeightForPinnedSave
        // A wide page gets the questions in two columns, not one phone-wide column in a field of nothing.
        val twoColumns = wide && maxWidth >= TwoColumnMinWidth
        ProfileLayout(
            pinSave,
            saveBar = {
                if (isExample) {
                    ExampleNote(
                        wide,
                    )
                } else {
                    SaveBar(readOnly, wide, saveLabel, inScroll = !pinSave, onSave = save)
                }
            },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(QuestionGap),
                modifier =
                    Modifier
                        .widthIn(max = if (twoColumns) TwoColumnMaxWidth else FormMaxWidth)
                        .fillMaxWidth()
                        .padding(if (wide) Spacing.Section else Spacing.Xl),
            ) {
                // Inside the path the step bar is the header. A form that creates a new assessment has
                // no path around it yet, so it keeps a header and a way back of its own.
                if (!framed) {
                    ScreenHeader(
                        overline = stringResource(Res.string.step_profile),
                        backDescription = stringResource(Res.string.back),
                        onBack = onBack.takeUnless { wide },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                    Text(
                        text = stringResource(Res.string.profile_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.profile_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // What the building is: its name, its place, its storeys, its material and what holds it up.
                val basics: @Composable ColumnScope.() -> Unit = {
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { onDraftChange(draft.copy(title = it.take(MAX_TITLE_LENGTH))) },
                        label = { Text(stringResource(Res.string.profile_name)) },
                        singleLine = true,
                        shape = StructLensShapes.Control,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Where it is comes first: it decides which of the later questions are worth asking.
                    Question(stringResource(Res.string.profile_where)) {
                        // A guess from the device's region, offered and never recorded until confirmed.
                        if (suggestedCountry != null && profile.declaredPlace.isEmpty && !readOnly) {
                            val name = suggestedCountry.nameIn(LocalAppLanguage.current.content)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                            ) {
                                Text(
                                    text = stringResource(Res.string.location_suggest, name),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                SecondaryButton(
                                    text = stringResource(Res.string.location_suggest_yes, name),
                                    onClick = {
                                        val place =
                                            BuildingLocation(countryCode = suggestedCountry.code, countryName = name)
                                        update { withPlace(place) }
                                    },
                                )
                            }
                        }
                        // Closed while nothing is declared, so the form does not open on a list of every
                        // country; once a place exists the picker shows it on one line by itself.
                        var choosingPlace by rememberSaveable(
                            draft.id,
                        ) { mutableStateOf(!profile.declaredPlace.isEmpty) }
                        if (choosingPlace || !profile.declaredPlace.isEmpty) {
                            LocationPicker(
                                location = profile.declaredPlace,
                                onLocationChange = { place -> update { withPlace(place) } },
                                enabled = !readOnly,
                            )
                        } else if (!readOnly) {
                            SecondaryButton(
                                text = stringResource(Res.string.quick_place_choose),
                                onClick = { choosingPlace = true },
                            )
                        }
                    }

                    // A faster way to the facts everything else depends on. Open while they are missing,
                    // and one tap away afterwards; "none of these" closes it, and the questions are next.
                    var showExamples by rememberSaveable(draft.id) { mutableStateOf(profile.lacksDecisiveFacts) }
                    if (!readOnly) {
                        if (showExamples) {
                            HomeExampleGallery(
                                onDeclare = { declared ->
                                    update { declaring(declared) }
                                    showExamples = false
                                },
                                onNone = { showExamples = false },
                            )
                        } else {
                            SecondaryButton(
                                text = stringResource(Res.string.examples_show),
                                onClick = { showExamples = true },
                            )
                        }
                    }

                    Question(stringResource(Res.string.profile_q_storeys)) {
                        StoreysStepper(profile.storeys) { update { copy(storeys = it) } }
                    }
                    Question(stringResource(Res.string.profile_q_material)) {
                        MaterialChoices(profile.primaryMaterial) { update { copy(primaryMaterial = it) } }
                    }
                    StructuralSystemQuestion(profile.structuralSystem, enabled = !readOnly) {
                        update { copy(structuralSystem = it) }
                    }
                    MemberSizesQuestion(draft.id, profile.memberSizes, enabled = !readOnly) {
                        update { copy(memberSizes = it) }
                    }
                }
                // What happened to it and around it, and the way to its drawings.
                val rest: @Composable ColumnScope.() -> Unit = {
                    // What the declared kind of land and material call for; none is asked otherwise.
                    contextQuestionsFor(profile).forEach { question ->
                        Question(question.textIn(LocalAppLanguage.current.content)) {
                            AnswerSelector(profile.siteContext.answerTo(question)) { answer ->
                                update { copy(siteContext = siteContext.withAnswer(question, answer)) }
                            }
                        }
                    }
                    Question(stringResource(Res.string.profile_q_expansion)) {
                        AnswerSelector(profile.hasVerticalExpansion) { update { copy(hasVerticalExpansion = it) } }
                    }
                    if (profile.hasVerticalExpansion == Answer.YES) {
                        FollowUps {
                            Question(stringResource(Res.string.profile_q_engineer)) {
                                AnswerSelector(profile.expansionAssessedByEngineer) {
                                    update { copy(expansionAssessedByEngineer = it) }
                                }
                            }
                        }
                    }
                    Question(stringResource(Res.string.profile_q_open_ground)) {
                        AnswerSelector(profile.hasOpenGroundFloor) { update { copy(hasOpenGroundFloor = it) } }
                    }
                    Question(stringResource(Res.string.profile_q_foundation)) {
                        AnswerSelector(
                            profile.hasFoundationInformation,
                        ) { update { copy(hasFoundationInformation = it) } }
                        if (profile.hasFoundationInformation == Answer.UNKNOWN) {
                            Text(
                                text = stringResource(Res.string.profile_foundation_unknown),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Only a building with more than one storey has other floors to ask about.
                    if ((profile.storeys ?: 1) > 1) {
                        Question(stringResource(Res.string.storeys_alike_question)) {
                            AnswerSelector(profile.storeysAlike) { update { copy(storeysAlike = it) } }
                            Text(
                                text = stringResource(Res.string.roof_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Question(stringResource(Res.string.roof_question)) {
                        val roofNames =
                            mapOf(
                                RoofShape.FLAT to stringResource(Res.string.roof_flat),
                                RoofShape.SLOPED to stringResource(Res.string.roof_sloped),
                                RoofShape.UNKNOWN to stringResource(Res.string.roof_unknown),
                            )
                        SegmentedAnswer(
                            options = roofNames.keys.toList(),
                            selected = profile.roofShape,
                            labelOf = { roofNames.getValue(it) },
                            onSelect = { update { copy(roofShape = it) } },
                        )
                        Text(
                            text = stringResource(Res.string.roof_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Offered only for an assessment that is already stored: the drawing is saved on its own.
                    if (onOpenPlan != null) PlanEntryCard(hasSketch = hasPlan, onOpen = onOpenPlan)
                    if (onOpenDrawings != null) DrawingsEntryCard(sheetCount = drawingSheets, onOpen = onOpenDrawings)
                    OptionalSection(
                        title = stringResource(Res.string.history_title),
                        answered = profile.history.answeredQuestions(),
                        questions = HISTORY_QUESTIONS,
                        expanded = ProfileSection.HISTORY in openSections,
                        onToggle = { onToggleSection(ProfileSection.HISTORY) },
                    ) {
                        HistorySection(profile.history, enabled = !readOnly) { update { copy(history = it) } }
                    }
                    // The one way to remove a single assessment. It asks before anything is removed.
                    if (onDelete != null) {
                        if (readOnly) {
                            Text(
                                text = stringResource(Res.string.assessment_delete_busy),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SecondaryButton(
                            text = stringResource(Res.string.assessment_delete),
                            onClick = onDelete,
                            enabled = !readOnly,
                            contentColor = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Section)) {
                        Column(Modifier.weight(1f), Arrangement.spacedBy(QuestionGap), content = basics)
                        Column(Modifier.weight(1f), Arrangement.spacedBy(QuestionGap), content = rest)
                    }
                } else {
                    basics()
                    rest()
                }
            }
        }
    }
}

/** The questions in a scrolling column, with the save bar fixed under it or as its last item. */
@Composable
private fun ProfileLayout(
    pinSave: Boolean,
    saveBar: @Composable () -> Unit,
    questions: @Composable () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        ) {
            questions()
            if (!pinSave) saveBar()
        }
        if (pinSave) {
            // Outside the scrolling part: saving is one tap away from any question.
            Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(MaterialTheme.colorScheme.outlineVariant))
            saveBar()
        }
    }
}

/** Said where the save button would be, on an example: these answers are only to look at. */
@Composable
private fun ExampleNote(wide: Boolean) {
    Text(
        text = stringResource(Res.string.inspection_demo_read_only),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = if (wide) Spacing.Section else Spacing.Xl, vertical = Spacing.Sm),
    )
}

/** The button that saves the form and moves on, with the reason when it is disabled. */
@Composable
private fun SaveBar(
    readOnly: Boolean,
    wide: Boolean,
    label: String,
    inScroll: Boolean,
    onSave: () -> Unit,
) {
    val side = if (wide) Spacing.Section else Spacing.Xl
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier =
            Modifier
                .widthIn(max = FormMaxWidth)
                .fillMaxWidth()
                .padding(start = side, end = side, top = if (inScroll) 0.dp else Spacing.Md, bottom = Spacing.Md),
    ) {
        if (readOnly) {
            Text(
                text = stringResource(Res.string.profile_busy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PrimaryButton(
            text = label,
            onClick = onSave,
            enabled = !readOnly,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * What is saved from the form: an answer about the expansion review is meaningless once the
 * expansion itself is not a "yes", and the same goes for the follow-ups of the history questions.
 */
private fun BuildingProfile.normalized(): BuildingProfile =
    copy(
        expansionAssessedByEngineer =
            if (hasVerticalExpansion == Answer.YES) expansionAssessedByEngineer else Answer.UNKNOWN,
        history = history.normalized(),
    )

@Composable
internal fun Question(
    text: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}

/** The number of storeys. Stepping below the range returns to "not sure" rather than inventing a value. */
@Composable
internal fun StoreysStepper(
    storeys: Int?,
    onChange: (Int?) -> Unit,
) {
    NumberStepper(
        value = storeys,
        unknownLabel = stringResource(Res.string.answer_unknown),
        decreaseDescription = stringResource(Res.string.profile_storey_less),
        increaseDescription = stringResource(Res.string.profile_storey_more),
        onDecrease = { onChange(storeys?.minus(1)?.takeIf { it in STOREYS_RANGE }) },
        onIncrease = { onChange(storeys?.plus(1)?.coerceAtMost(STOREYS_RANGE.last) ?: STOREYS_RANGE.first) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MaterialChoices(
    selected: ConstructionMaterial,
    also: ConstructionMaterial? = null,
    onSelect: (ConstructionMaterial) -> Unit,
) {
    // A material the form does not usually offer is listed too when it is the one being reviewed.
    val choices = (listOfNotNull(also) + MATERIAL_CHOICES).distinct().sortedBy { it == ConstructionMaterial.UNKNOWN }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = Modifier.selectableGroup(),
    ) {
        choices.forEach { material ->
            ChoicePill(label = material.label(), selected = material == selected, onClick = { onSelect(material) })
        }
    }
}

@Composable
internal fun AnswerSelector(
    selected: Answer,
    onSelect: (Answer) -> Unit,
) {
    val labels = Answer.entries.associateWith { it.label() }
    SegmentedAnswer(
        options = Answer.entries,
        selected = selected,
        labelOf = { labels.getValue(it) },
        onSelect = onSelect,
    )
}
