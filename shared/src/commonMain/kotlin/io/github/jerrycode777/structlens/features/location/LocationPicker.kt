package io.github.jerrycode777.structlens.features.location

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.Countries
import io.github.jerrycode777.structlens.core.domain.Country
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.location.PeruDepartment
import io.github.jerrycode777.structlens.core.location.PeruDivisions
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.SegmentedAnswer
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.LocalAppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.location_change
import io.github.jerrycode777.structlens.resources.location_country_change
import io.github.jerrycode777.structlens.resources.location_country_label
import io.github.jerrycode777.structlens.resources.location_country_search
import io.github.jerrycode777.structlens.resources.location_department_label
import io.github.jerrycode777.structlens.resources.location_department_search
import io.github.jerrycode777.structlens.resources.location_done
import io.github.jerrycode777.structlens.resources.location_map_hint
import io.github.jerrycode777.structlens.resources.location_no_match
import io.github.jerrycode777.structlens.resources.location_not_sure
import io.github.jerrycode777.structlens.resources.location_privacy
import io.github.jerrycode777.structlens.resources.location_province_label
import io.github.jerrycode777.structlens.resources.location_region_label
import io.github.jerrycode777.structlens.resources.location_selected_none
import io.github.jerrycode777.structlens.resources.location_setting_coast
import io.github.jerrycode777.structlens.resources.location_setting_highlands
import io.github.jerrycode777.structlens.resources.location_setting_label
import io.github.jerrycode777.structlens.resources.location_setting_other
import io.github.jerrycode777.structlens.resources.location_setting_rainforest
import io.github.jerrycode777.structlens.resources.location_settlement_label
import io.github.jerrycode777.structlens.resources.location_settlement_rural
import io.github.jerrycode777.structlens.resources.location_settlement_urban
import io.github.jerrycode777.structlens.resources.location_summary_label
import org.jetbrains.compose.resources.stringResource

internal const val LOCATION_MAP_TAG = "location-map"
internal const val LOCATION_SELECTED_TAG = "location-selected"
internal const val LOCATION_COUNTRY_SEARCH_TAG = "location-country-search"
internal const val LOCATION_DEPARTMENT_SEARCH_TAG = "location-department-search"
internal const val LOCATION_REGION_TAG = "location-region"
internal const val LOCATION_COUNTRY_LIST_TAG = "location-country-list"
internal const val LOCATION_DEPARTMENT_LIST_TAG = "location-department-list"

/**
 * Asks where the building is without asking for an address: the country, then the department and
 * province for Peru or a typed region elsewhere, then the kind of land and whether it is a town or
 * the countryside. Everything works offline; there is no map service behind it.
 *
 * For Peru the departments are drawn as a map to tap on. The list next to the map offers exactly
 * the same choices, so nobody needs the map: it is there for whoever finds their department faster
 * by its shape, and the list is what a screen reader and a keyboard use.
 *
 * The picker keeps no location of its own: [location] is what is shown and every change is handed
 * to [onLocationChange], so the caller decides how to save it (see `BuildingProfile.withPlace`).
 * Only what is typed in a search box, and whether the map and the lists are open, live here.
 *
 * @param animated false to skip the map's transitions, for tests and still pictures.
 * @param startOpen true to show the map and the lists at once even when a place is already chosen.
 */
@Composable
fun LocationPicker(
    location: BuildingLocation,
    onLocationChange: (BuildingLocation) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    animated: Boolean = true,
    startOpen: Boolean = false,
) {
    val language = LocalAppLanguage.current.content
    val change: (BuildingLocation) -> Unit = { next -> if (enabled && next != location) onLocationChange(next) }
    // A place that is already chosen is shown as one line; the map and the lists open on request.
    var choosing by rememberSaveable { mutableStateOf(startOpen || location.division == null) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
        Text(
            text = stringResource(Res.string.location_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlaceSummary(location, language, choosing, enabled) { choosing = !choosing }
        if (choosing) {
            CountryChooser(location, language, enabled, change)
            when {
                location.isInPeru -> PeruChooser(location, enabled, animated, change)
                location.countryName != null -> RegionField(location, enabled, change)
            }
        }
        SettingChooser(location, change)
    }
}

/**
 * The chosen place in one line, for example "Arequipa · Caylloma — highlands, town or city", with
 * the button that opens or closes the map and the lists. Everything in it is what the owner declared.
 */
@Composable
private fun PlaceSummary(
    location: BuildingLocation,
    language: Language,
    choosing: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val place =
        listOfNotNull(location.division, location.subdivision).joinToString(" · ").ifEmpty {
            location.countryNameIn(language) ?: stringResource(Res.string.location_selected_none)
        }
    val qualifiers =
        listOfNotNull(
            location.setting
                .takeIf { it != GeographicSetting.UNKNOWN }
                ?.label()
                ?.lowercase(),
            location.settlement
                .takeIf { it != SettlementKind.UNKNOWN }
                ?.label()
                ?.lowercase(),
        ).joinToString(", ")
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Md), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Xxs)) {
            MonoLabel(stringResource(Res.string.location_summary_label))
            Text(
                text = if (qualifiers.isEmpty()) place else "$place — $qualifiers",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag(LOCATION_SELECTED_TAG),
            )
        }
        // Closing is offered once there is a place to go back to; opening always is.
        if (!choosing || location.division != null) {
            SecondaryButton(
                text = stringResource(if (choosing) Res.string.location_done else Res.string.location_change),
                onClick = onToggle,
                enabled = enabled,
            )
        }
    }
}

/** The chosen country with a button to change it, or the searchable list of countries. */
@Composable
private fun CountryChooser(
    location: BuildingLocation,
    language: Language,
    enabled: Boolean,
    onChange: (BuildingLocation) -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(location.countryName == null) }
    var query by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(stringResource(Res.string.location_country_label), style = MaterialTheme.typography.labelLarge)
        if (!choosing) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = location.countryNameIn(language).orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = stringResource(Res.string.location_country_change),
                    onClick = { choosing = true },
                    enabled = enabled,
                )
            }
        } else {
            SearchField(stringResource(Res.string.location_country_search), query, LOCATION_COUNTRY_SEARCH_TAG) {
                query = it
            }
            val matches = remember(query, language) { Countries.matching(query, language) }
            OptionList(
                tag = LOCATION_COUNTRY_LIST_TAG,
                options = matches,
                key = Country::code,
                label = { it.nameIn(language) },
                isSelected = { it.code == location.countryCode },
                onSelect = { country ->
                    if (enabled) {
                        choosing = false
                        query = ""
                    }
                    if (country.code != location.countryCode) {
                        // Another country: the department or region of the previous one no longer applies.
                        onChange(
                            BuildingLocation(
                                countryCode = country.code,
                                countryName = country.nameIn(language),
                                setting = location.setting,
                                settlement = location.settlement,
                            ),
                        )
                    }
                },
            )
        }
    }
}

/**
 * Peru: the map of departments with the list of the same departments, then the provinces of the
 * chosen one. On a phone the map is a band of fixed height above the list, so the list is never a
 * screen away; from [WIDE_LAYOUT] on, the map stands beside the lists.
 */
@Composable
private fun PeruChooser(
    location: BuildingLocation,
    enabled: Boolean,
    animated: Boolean,
    onChange: (BuildingLocation) -> Unit,
) {
    val selected = remember(location.division) { PeruDivisions.byName(location.division) }
    val select: (PeruDepartment) -> Unit = { department ->
        if (department != selected) onChange(location.copy(division = department.name, subdivision = null))
    }
    val lists: @Composable (Modifier) -> Unit = { listModifier ->
        Column(listModifier, verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
            DepartmentList(selected, select)
            if (selected != null) ProvinceChooser(selected, location, onChange)
        }
    }
    val hint: @Composable () -> Unit = {
        Text(
            text = stringResource(Res.string.location_map_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= WIDE_LAYOUT) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xl)) {
                Column(Modifier.weight(MAP_SHARE), verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    PeruDepartmentMap(
                        selected,
                        enabled,
                        select,
                        Modifier.fillMaxWidth().height(WIDE_MAP_HEIGHT),
                        animated,
                    )
                    hint()
                }
                lists(Modifier.weight(1f - MAP_SHARE))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
                PeruDepartmentMap(selected, enabled, select, Modifier.fillMaxWidth().height(PHONE_MAP_HEIGHT), animated)
                hint()
                lists(Modifier.fillMaxWidth())
            }
        }
    }
}

/** The departments as a searchable list: the same choices as the map, for whoever does not use it. */
@Composable
private fun DepartmentList(
    selected: PeruDepartment?,
    onSelect: (PeruDepartment) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(stringResource(Res.string.location_department_label), style = MaterialTheme.typography.labelLarge)
        SearchField(
            stringResource(Res.string.location_department_search),
            query,
            LOCATION_DEPARTMENT_SEARCH_TAG,
        ) { query = it }
        OptionList(
            tag = LOCATION_DEPARTMENT_LIST_TAG,
            options = remember(query) { PeruDivisions.matching(query) },
            key = PeruDepartment::code,
            label = PeruDepartment::name,
            isSelected = { it == selected },
            onSelect = onSelect,
        )
    }
}

/** The provinces of [department] as pills. "Not sure" is a lasting answer and is the one chosen at first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProvinceChooser(
    department: PeruDepartment,
    location: BuildingLocation,
    onChange: (BuildingLocation) -> Unit,
) {
    Choice(stringResource(Res.string.location_province_label, department.name)) {
        ChoicePill(
            label = stringResource(Res.string.location_not_sure),
            selected = location.subdivision == null,
            onClick = { onChange(location.copy(subdivision = null)) },
        )
        department.provinces.forEach { province ->
            ChoicePill(
                label = province,
                selected = location.subdivision == province,
                onClick = { onChange(location.copy(subdivision = province)) },
            )
        }
    }
}

/**
 * Any other country: the state, region or department is typed. Only letters and the punctuation of
 * a place name can be typed, which is what the profile accepts as a place.
 */
@Composable
private fun RegionField(
    location: BuildingLocation,
    enabled: Boolean,
    onChange: (BuildingLocation) -> Unit,
) {
    var text by remember(location.countryCode, location.countryName) { mutableStateOf(location.division.orEmpty()) }
    // A region set from outside replaces what is typed; a region the caller did not accept does not erase it.
    LaunchedEffect(location.division) {
        val saved = location.division
        if (saved != null && saved != text.trim()) text = saved
    }
    OutlinedTextField(
        value = text,
        onValueChange = { typed ->
            val accepted =
                typed
                    .filter { it.isLetter() || it in PLACE_NAME_PUNCTUATION }
                    .take(BuildingProfile.MAX_PLACE_NAME_LENGTH)
            text = accepted
            onChange(location.copy(division = accepted.trim().ifEmpty { null }, subdivision = null))
        },
        label = { Text(stringResource(Res.string.location_region_label)) },
        singleLine = true,
        enabled = enabled,
        shape = StructLensShapes.Control,
        modifier = Modifier.fillMaxWidth().testTag(LOCATION_REGION_TAG),
    )
}

/** The kind of land and whether it is a town or the countryside. Both are the owner's own description. */
@Composable
private fun SettingChooser(
    location: BuildingLocation,
    onChange: (BuildingLocation) -> Unit,
) {
    Choice(stringResource(Res.string.location_setting_label)) {
        GeographicSetting.entries.forEach { setting ->
            ChoicePill(
                label = setting.label(),
                selected = location.setting == setting,
                onClick = { onChange(location.copy(setting = setting)) },
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(stringResource(Res.string.location_settlement_label), style = MaterialTheme.typography.labelLarge)
        val labels = SettlementKind.entries.associateWith { it.label() }
        SegmentedAnswer(
            options = SettlementKind.entries,
            selected = location.settlement,
            labelOf = labels::getValue,
            onSelect = { onChange(location.copy(settlement = it)) },
        )
    }
}

@Composable
private fun GeographicSetting.label(): String =
    stringResource(
        when (this) {
            GeographicSetting.COAST -> Res.string.location_setting_coast
            GeographicSetting.HIGHLANDS -> Res.string.location_setting_highlands
            GeographicSetting.RAINFOREST -> Res.string.location_setting_rainforest
            GeographicSetting.OTHER -> Res.string.location_setting_other
            GeographicSetting.UNKNOWN -> Res.string.location_not_sure
        },
    )

@Composable
private fun SettlementKind.label(): String =
    stringResource(
        when (this) {
            SettlementKind.URBAN -> Res.string.location_settlement_urban
            SettlementKind.RURAL -> Res.string.location_settlement_rural
            SettlementKind.UNKNOWN -> Res.string.location_not_sure
        },
    )

/** A labelled group of pills where one is chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choice(
    label: String,
    pills: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier.selectableGroup(),
        ) { pills() }
    }
}

@Composable
private fun SearchField(
    label: String,
    query: String,
    tag: String,
    onQuery: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = { onQuery(it.take(BuildingProfile.MAX_PLACE_NAME_LENGTH)) },
        label = { Text(label) },
        singleLine = true,
        shape = StructLensShapes.Control,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/**
 * A list of names where one is chosen, in a box of limited height that scrolls on its own, so a
 * long list never pushes the rest of the form off the screen.
 */
@Composable
private fun <T> OptionList(
    tag: String,
    options: List<T>,
    key: (T) -> Any,
    label: (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (options.isEmpty()) {
        MonoLabel(stringResource(Res.string.location_no_match))
        return
    }
    val listState = rememberLazyListState()
    val selectedIndex = options.indexOfFirst(isSelected)
    // A choice made somewhere else, on the map for instance, is brought into view in the list.
    LaunchedEffect(selectedIndex, options.size) {
        val hidden = listState.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex }
        if (selectedIndex >= 0 && hidden) listState.scrollToItem(selectedIndex)
    }
    LazyColumn(
        state = listState,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = MAX_LIST_HEIGHT)
                .clip(StructLensShapes.Control)
                .background(colors.surface)
                .border(Dimens.Hairline, StructLensTheme.palette.controlBorder, StructLensShapes.Control)
                .testTag(tag)
                .selectableGroup(),
    ) {
        items(options, key = key) { option ->
            val selected = isSelected(option)
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.TouchTarget)
                        .background(if (selected) colors.primaryContainer else colors.surface)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(option) })
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                )
            }
        }
    }
}

private const val PLACE_NAME_PUNCTUATION = " -'.,"

/** From this width on the map stands beside the lists instead of above them. */
private val WIDE_LAYOUT = 480.dp
private const val MAP_SHARE = 0.46f
private val PHONE_MAP_HEIGHT = 264.dp
private val WIDE_MAP_HEIGHT = 420.dp
private val MAX_LIST_HEIGHT = 248.dp
