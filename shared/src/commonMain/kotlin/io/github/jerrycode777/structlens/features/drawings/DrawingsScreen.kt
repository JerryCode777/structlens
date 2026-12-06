package io.github.jerrycode777.structlens.features.drawings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingReading
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.evidence.FramedPhoto
import io.github.jerrycode777.structlens.core.evidence.PhotoPicker
import io.github.jerrycode777.structlens.core.evidence.storedImage
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.ScreenHeader
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.findings.label
import io.github.jerrycode777.structlens.features.inspection.EvidenceImage
import io.github.jerrycode777.structlens.features.inspection.EvidenceImageLoader
import io.github.jerrycode777.structlens.features.inspection.FramedPhotoLoader
import io.github.jerrycode777.structlens.features.photo.AnnotatedPhoto
import io.github.jerrycode777.structlens.features.settings.demoAccessMessage
import io.github.jerrycode777.structlens.features.shell.SystemBackHandler
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.drawings_empty
import io.github.jerrycode777.structlens.resources.drawings_entry_body
import io.github.jerrycode777.structlens.resources.drawings_entry_count
import io.github.jerrycode777.structlens.resources.drawings_entry_edit
import io.github.jerrycode777.structlens.resources.drawings_entry_open
import io.github.jerrycode777.structlens.resources.drawings_entry_title
import io.github.jerrycode777.structlens.resources.drawings_how
import io.github.jerrycode777.structlens.resources.drawings_intro
import io.github.jerrycode777.structlens.resources.drawings_kind_label
import io.github.jerrycode777.structlens.resources.drawings_note_label
import io.github.jerrycode777.structlens.resources.drawings_notice_failed
import io.github.jerrycode777.structlens.resources.drawings_notice_gone
import io.github.jerrycode777.structlens.resources.drawings_notice_no_reading
import io.github.jerrycode777.structlens.resources.drawings_notice_picker
import io.github.jerrycode777.structlens.resources.drawings_notice_too_large
import io.github.jerrycode777.structlens.resources.drawings_notice_too_many
import io.github.jerrycode777.structlens.resources.drawings_notice_unsupported
import io.github.jerrycode777.structlens.resources.drawings_overline
import io.github.jerrycode777.structlens.resources.drawings_pick
import io.github.jerrycode777.structlens.resources.drawings_read
import io.github.jerrycode777.structlens.resources.drawings_read_consent
import io.github.jerrycode777.structlens.resources.drawings_read_send
import io.github.jerrycode777.structlens.resources.drawings_reading
import io.github.jerrycode777.structlens.resources.drawings_reading_illegible
import io.github.jerrycode777.structlens.resources.drawings_reading_kind
import io.github.jerrycode777.structlens.resources.drawings_reading_limits
import io.github.jerrycode777.structlens.resources.drawings_reading_shows
import io.github.jerrycode777.structlens.resources.drawings_reading_shows_nothing
import io.github.jerrycode777.structlens.resources.drawings_remove
import io.github.jerrycode777.structlens.resources.drawings_sheet_number
import io.github.jerrycode777.structlens.resources.drawings_take
import io.github.jerrycode777.structlens.resources.drawings_view
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the screen asks its caller to do. Every action is saved by the caller; the screen keeps no sheets. */
class DrawingsActions(
    val onKind: (DrawingSheet, DrawingKind) -> Unit,
    val onNote: (DrawingSheet, String) -> Unit,
    val onRemove: (DrawingSheet) -> Unit,
    /** Asks the AI to look at a sheet. Null when no AI is set up: the button is then not shown. */
    val onRead: ((DrawingSheet) -> Unit)?,
)

internal const val DRAWING_VIEWER_TAG = "drawing-viewer"

/**
 * The drawings of one building: a list of sheets, each an image with the kind the owner gives it,
 * an optional note and, if asked for, what an AI model made of it. Tapping a sheet opens it in the
 * same zoomable viewer as a photo.
 *
 * A sheet is a document, not a photo of the building, and the screen says so: nothing here feeds
 * the photo review.
 *
 * @param picker opens the camera or the image picker; the caller stores what comes back.
 * @param notice what went wrong with the last action, or null.
 * @param readingSheetId the sheet the AI is looking at right now, or null.
 * @param sendsToProvider true when asking the AI sends the image to a live provider, so the button says so.
 * @param showBack false to leave out its own way back.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawingsScreen(
    title: String,
    sheets: List<DrawingSheet>,
    picker: PhotoPicker,
    actions: DrawingsActions,
    thumbnailLoader: EvidenceImageLoader?,
    framedLoader: FramedPhotoLoader?,
    showBack: Boolean,
    onBack: () -> Unit,
    wide: Boolean,
    notice: DrawingsNotice? = null,
    pickerFailed: Boolean = false,
    readingSheetId: String? = null,
    sendsToProvider: Boolean = false,
    enabled: Boolean = true,
) {
    var viewingId by rememberSaveable { mutableStateOf<String?>(null) }
    val viewing = sheets.firstOrNull { it.id == viewingId }
    if (viewing != null) {
        SystemBackHandler(enabled = true) { viewingId = null }
        SheetViewer(viewing, sheets.indexOf(viewing) + 1, framedLoader, onBack = { viewingId = null })
        return
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(if (wide) Spacing.Section else Spacing.Lg),
        ) {
            ScreenHeader(
                overline = stringResource(Res.string.drawings_overline),
                title = title,
                backDescription = stringResource(Res.string.back),
                onBack = onBack.takeIf { showBack },
            )
            Text(stringResource(Res.string.drawings_intro), style = MaterialTheme.typography.bodyMedium)
            Text(
                text = stringResource(Res.string.drawings_how),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                if (picker.canTakePhoto) {
                    PrimaryButton(stringResource(Res.string.drawings_take), picker::takePhoto, enabled = enabled)
                    SecondaryButton(stringResource(Res.string.drawings_pick), picker::pickImage, enabled = enabled)
                } else {
                    PrimaryButton(stringResource(Res.string.drawings_pick), picker::pickImage, enabled = enabled)
                }
            }
            noticeText(notice, pickerFailed)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            if (sheets.isEmpty()) {
                Text(
                    text = stringResource(Res.string.drawings_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            sheets.forEachIndexed { index, sheet ->
                SheetCard(
                    sheet = sheet,
                    number = index + 1,
                    actions = actions,
                    thumbnailLoader = thumbnailLoader,
                    isReading = sheet.id == readingSheetId,
                    sendsToProvider = sendsToProvider,
                    enabled = enabled && readingSheetId == null,
                    onView = { viewingId = sheet.id },
                )
            }
        }
    }
}

@Composable
private fun noticeText(
    notice: DrawingsNotice?,
    pickerFailed: Boolean,
): String? =
    when (notice) {
        DrawingsNotice.UnsupportedImage -> {
            stringResource(Res.string.drawings_notice_unsupported)
        }

        DrawingsNotice.TooLarge -> {
            stringResource(Res.string.drawings_notice_too_large)
        }

        DrawingsNotice.TooManySheets -> {
            stringResource(Res.string.drawings_notice_too_many)
        }

        DrawingsNotice.AssessmentGone -> {
            stringResource(Res.string.drawings_notice_gone)
        }

        DrawingsNotice.NothingRecorded -> {
            stringResource(Res.string.drawings_notice_no_reading)
        }

        is DrawingsNotice.AssistantFailed -> {
            stringResource(notice.kind.demoAccessMessage() ?: Res.string.drawings_notice_failed)
        }

        null -> {
            if (pickerFailed) stringResource(Res.string.drawings_notice_picker) else null
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetCard(
    sheet: DrawingSheet,
    number: Int,
    actions: DrawingsActions,
    thumbnailLoader: EvidenceImageLoader?,
    isReading: Boolean,
    sendsToProvider: Boolean,
    enabled: Boolean,
    onView: () -> Unit,
) {
    val name = stringResource(Res.string.drawings_sheet_number, number)
    StructLensCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md), modifier = Modifier.padding(Spacing.Lg)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EvidenceImage(
                    evidence = sheet.storedImage(),
                    imageLoader = thumbnailLoader,
                    contentDescription = stringResource(Res.string.drawings_view, number),
                    modifier =
                        Modifier
                            .size(THUMBNAIL)
                            .clip(StructLensShapes.Inset)
                            .clickable(role = Role.Button, onClick = onView),
                    contentScale = ContentScale.Crop,
                )
                Text(name, style = MaterialTheme.typography.titleMedium)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                Text(stringResource(Res.string.drawings_kind_label), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    modifier = Modifier.selectableGroup(),
                ) {
                    DrawingKind.entries.forEach { kind ->
                        ChoicePill(
                            label = kind.label(),
                            selected = sheet.kind == kind,
                            onClick = { if (enabled && sheet.kind != kind) actions.onKind(sheet, kind) },
                        )
                    }
                }
            }
            NoteField(sheet, enabled, actions.onNote)
            sheet.reading?.let { Reading(it) }
            if (isReading) {
                Text(stringResource(Res.string.drawings_reading), style = MaterialTheme.typography.bodyMedium)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                actions.onRead?.let { read ->
                    SecondaryButton(
                        text =
                            stringResource(
                                if (sendsToProvider) Res.string.drawings_read_send else Res.string.drawings_read,
                            ),
                        onClick = { read(sheet) },
                        enabled = enabled,
                    )
                }
                SecondaryButton(
                    stringResource(Res.string.drawings_remove),
                    { actions.onRemove(sheet) },
                    enabled = enabled,
                )
            }
            if (actions.onRead != null && sendsToProvider) {
                Text(
                    text = stringResource(Res.string.drawings_read_consent),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The owner's note. It is typed here and handed over a moment after the last key, not on every key. */
@Composable
private fun NoteField(
    sheet: DrawingSheet,
    enabled: Boolean,
    onNote: (DrawingSheet, String) -> Unit,
) {
    var draft by remember(sheet.id) { mutableStateOf(sheet.note.orEmpty()) }
    LaunchedEffect(draft) {
        delay(NOTE_SAVE_DELAY_MILLIS)
        if (DrawingSheet.noteOf(draft) != sheet.note) onNote(sheet, draft)
    }
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it.take(DrawingSheet.MAX_NOTE_LENGTH) },
        label = { Text(stringResource(Res.string.drawings_note_label)) },
        enabled = enabled,
        shape = StructLensShapes.Control,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** What the AI made of the sheet, always under the label of its source and with what it does not do. */
@Composable
private fun Reading(reading: DrawingReading) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        MonoLabel(InformationSource.AI_VISUAL_ANALYSIS.label().uppercase())
        if (reading.isLegible) {
            Text(
                text = stringResource(Res.string.drawings_reading_kind, reading.apparentKind.label()),
                style = MaterialTheme.typography.bodyMedium,
            )
            val shows =
                if (reading.shows.isEmpty()) {
                    stringResource(Res.string.drawings_reading_shows_nothing)
                } else {
                    stringResource(Res.string.drawings_reading_shows, contentsText(reading.shows))
                }
            Text(shows, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(stringResource(Res.string.drawings_reading_illegible), style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text = stringResource(Res.string.drawings_reading_limits),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One sheet as large as the screen allows, in the viewer photos use: pinch or scroll to zoom, drag to move. */
@Composable
private fun SheetViewer(
    sheet: DrawingSheet,
    number: Int,
    framedLoader: FramedPhotoLoader?,
    onBack: () -> Unit,
) {
    val shown by produceState<Pair<ImageBitmap, Int>?>(initialValue = null, sheet.id, framedLoader) {
        val framed: FramedPhoto? = framedLoader?.load(sheet.storedImage())
        value =
            try {
                framed?.let { it.bytes.decodeToImageBitmap() to it.orientation }
            } catch (_: IllegalArgumentException) {
                null
            }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = Modifier.fillMaxSize().padding(Spacing.Lg).testTag(DRAWING_VIEWER_TAG),
    ) {
        ScreenHeader(
            overline = stringResource(Res.string.drawings_overline),
            title = stringResource(Res.string.drawings_sheet_number, number),
            backDescription = stringResource(Res.string.back),
            onBack = onBack,
        )
        val image = shown
        if (image != null) {
            AnnotatedPhoto(
                bitmap = image.first,
                orientation = image.second,
                pins = emptyList(),
                onPinClick = {},
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        } else {
            EvidenceImage(
                evidence = sheet.storedImage(),
                imageLoader = null,
                contentDescription = stringResource(Res.string.drawings_view, number),
                modifier = Modifier.fillMaxWidth().aspectRatio(VIEWER_PLACEHOLDER_RATIO),
            )
        }
    }
}

private val THUMBNAIL = 88.dp
private const val VIEWER_PLACEHOLDER_RATIO = 4f / 3f
private const val NOTE_SAVE_DELAY_MILLIS = 600L

/** The way to the drawings, saying what they are for and how many sheets are already attached. */
@Composable
internal fun DrawingsEntryCard(
    sheetCount: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StructLensCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.padding(Spacing.Lg)) {
            Text(
                text = stringResource(Res.string.drawings_entry_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text =
                    if (sheetCount > 0) {
                        pluralStringResource(Res.plurals.drawings_entry_count, sheetCount, sheetCount)
                    } else {
                        stringResource(Res.string.drawings_entry_body)
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryButton(
                text =
                    stringResource(
                        if (sheetCount >
                            0
                        ) {
                            Res.string.drawings_entry_edit
                        } else {
                            Res.string.drawings_entry_open
                        },
                    ),
                onClick = onOpen,
            )
        }
    }
}
