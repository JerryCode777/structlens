package io.github.jerrycode777.structlens.features.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.StoryCard
import io.github.jerrycode777.structlens.core.game.xpOfStars
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.features.game.scene3d.FinishedLook
import io.github.jerrycode777.structlens.features.game.scene3d.finishedLookOf
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.game_map_enter
import io.github.jerrycode777.structlens.resources.game_map_go_next
import io.github.jerrycode777.structlens.resources.game_map_here
import io.github.jerrycode777.structlens.resources.game_map_level
import io.github.jerrycode777.structlens.resources.game_map_neighbourhood
import io.github.jerrycode777.structlens.resources.game_map_plot
import io.github.jerrycode777.structlens.resources.game_map_sites
import io.github.jerrycode777.structlens.resources.game_map_title
import io.github.jerrycode777.structlens.resources.game_map_walk_back
import io.github.jerrycode777.structlens.resources.game_map_walk_forward
import io.github.jerrycode777.structlens.resources.game_map_walk_side
import io.github.jerrycode777.structlens.resources.game_map_walk_side_back
import io.github.jerrycode777.structlens.resources.game_mode_free
import io.github.jerrycode777.structlens.resources.game_stars
import io.github.jerrycode777.structlens.resources.game_town_ai_vision
import io.github.jerrycode777.structlens.resources.game_town_own_home
import io.github.jerrycode777.structlens.resources.game_town_training_site
import io.github.jerrycode777.structlens.resources.game_xp
import io.github.jerrycode777.structlens.resources.game_xp_description
import io.github.jerrycode777.structlens.resources.game_xp_more
import io.github.jerrycode777.structlens.resources.game_xp_needs
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal const val GAME_LEVEL_CARD_TAG = "game-level-"
internal const val GAME_MAP_TAG = "game-map"
internal const val GAME_MAP_ENGINEER_TAG = "game-map-engineer"
internal const val GAME_MAP_LESSON_TAG = "game-map-lesson-"
internal const val GAME_MAP_BUILDING_UP_TAG = "game-map-building-up-"
internal const val GAME_MAP_PLACE_TAG = "game-map-place-"
internal const val GAME_MAP_WALK_BACK_TAG = "game-map-walk-back"
internal const val GAME_MAP_WALK_FORWARD_TAG = "game-map-walk-forward"
internal const val GAME_MAP_WALK_SIDE_TAG = "game-map-walk-side"
internal const val GAME_MAP_WALK_SIDE_BACK_TAG = "game-map-walk-side-back"
internal const val GAME_MAP_CROSSROADS_TAG = "game-map-crossroads"
internal const val GAME_MAP_ENTER_TAG = "game-map-enter"
internal const val GAME_MAP_LOCKED_TAG = "game-map-locked"
internal const val GAME_MAP_XP_TAG = "game-map-xp"

/**
 * The levels of the game as a town: plots along its road, each a building site with its client, then
 * the building finished once passed, with a sign that carries its number and its stars. A plot that is not open yet stands behind
 * a fence and says how much experience it needs; the one the player has reached hops a little and is marked.
 * A level opens with the experience it needs ([io.github.jerrycode777.structlens.core.game.requiredXp]),
 * earned with stars; the header shows the stars and the experience.
 *
 * In a window that lies down the path is a street that runs to the right; in one that stands up it is
 * a track that climbs, with the first level at the bottom. Either way it scrolls, and it opens with
 * the plot the player has reached in view.
 *
 * The town goes two ways. At the start of the main road is a crossroads, where a side street branches
 * off to the player's own neighbourhood: the training site, their real home and the free site, which are
 * not levels. Along a
 * street that runs to the right the side street goes down, under it; up a track that climbs it goes to
 * the right. The engineer walks along the roads, from one to the other through the crossroads.
 *
 * @param buildings the levels, whole buildings, each chapter's sign before the first of it by [buildingChapterOf].
 * @param onSkipAhead called when the title is held: opens the whole buildings for testing. Nothing shows it.
 * @param onBack the way back to the title of the game; null hides it.
 * @param animated false to draw the map still, for tests and still pictures.
 * @param walker where the engineer was left the last time the map was shown, or null to stand them at
 *   the plot reached. When a level was passed since, they walk on from there to the plot reached now.
 * @param onWalker where the engineer is left now: kept by the caller and given back as [walker].
 * @param reducedMotion true to move the engineer at once, with no walk.
 * @param onOwnHome opens the professional mode, from the player's own home on the side street; null
 *   leaves the home off the map. It is a real home: no stars and no test.
 * @param onFreeSite opens the free site, past the home on the side street; null leaves it off the map.
 * @param onTrainingSite opens the tutorial on the training site, the first place down the side street,
 *   always open; null leaves it off the map. With none of the three, there is no side street and no crossroads.
 * @param experience the player's experience; by default what the stars of [buildings] earn.
 * @param freeSiteXpNeeded the experience the free site needs: while [experience] is less it is locked.
 * @param opensOnArrival the id of a level to open as the map is shown: the engineer walks to it, and it
 *   opens when they arrive; at once with [reducedMotion]. The town is the way from one level to the next.
 * @param onArrived called as soon as [opensOnArrival] is taken up, so the caller forgets it.
 * @param askTraining true to have the firm's senior ask, over the town, whether the player wants to learn
 *   the basics on the training site; [onTrainingAnswer] hears the answer. Yes walks the engineer there and
 *   opens it; no only closes the question.
 * @param goToOpen true to show the board of places to go to as the map is shown, for still pictures.
 *
 * From the header, Go to sends the engineer at once, in a short run of [TRAVEL_MILLIS], to the real home,
 * the next project, the free site or the training site; the way in then shows, and nothing opens by
 * itself. On a keyboard, H does the same for the real home. No ordinary walk takes longer than
 * [LONGEST_WALK], however far it goes.
 */
@Composable
fun GameMapScreen(
    buildings: List<MapBuilding>,
    onBack: (() -> Unit)?,
    wide: Boolean,
    modifier: Modifier = Modifier,
    buildingChapterOf: (BuildingLevel) -> StoryCard? = { null },
    onSkipAhead: (() -> Unit)? = null,
    animated: Boolean = true,
    walker: TownWalker? = null,
    onWalker: (TownWalker) -> Unit = {},
    reducedMotion: Boolean = false,
    onOwnHome: (() -> Unit)? = null,
    onFreeSite: (() -> Unit)? = null,
    experience: Int = xpOfStars(buildings.sumOf { it.stars }),
    freeSiteXpNeeded: Int = 0,
    opensOnArrival: String? = null,
    onArrived: () -> Unit = {},
    onTrainingSite: (() -> Unit)? = null,
    askTraining: Boolean = false,
    onTrainingAnswer: (yes: Boolean) -> Unit = {},
    goToOpen: Boolean = false,
) {
    val colors = gameColors()
    // What stands in the town: the town's own places along the side street, the crossroads, then along the
    // main road each chapter's sign and the plots of its levels.
    val sidePlaces =
        listOfNotNull(
            onTrainingSite?.let { MapSlot.Place(TownPlace.TRAINING_SITE, it) },
            onOwnHome?.let { MapSlot.Place(TownPlace.OWN_HOME, it) },
            onFreeSite?.let { MapSlot.Place(TownPlace.FREE_SITE, it, locked = experience < freeSiteXpNeeded) },
        )
    val mainSlots =
        buildings.flatMap { building ->
            listOfNotNull(
                buildingChapterOf(building.level)?.let { MapSlot.Chapter(it, building.level.number) },
                MapSlot.Building(building),
            )
        }
    val crossroadsAt = sidePlaces.size.takeIf { sidePlaces.isNotEmpty() }
    val slots = sidePlaces + listOfNotNull(MapSlot.Crossroads.takeIf { crossroadsAt != null }) + mainSlots
    val mainStart = slots.size - mainSlots.size
    val roads =
        TownRoads(
            main = (mainStart until slots.size).toList(),
            side = sidePlaces.indices.toList(),
            crossroads = crossroadsAt,
            signs = slots.indices.filter { slots[it] is MapSlot.Chapter }.toSet(),
        )
    // The plot the player has reached: the last one that is open.
    val reached = buildings.lastOrNull { it.open }?.level?.id
    val reachedAt = slots.indexOfFirst { it.id == reached }
    val moves = animated && !reducedMotion
    // Where the engineer stands: where they were left, when they can walk on from there.
    var standing by remember {
        val left = walker?.let { w -> slots.indexOfFirst { it.id == w.at } } ?: -1
        mutableStateOf(if (left >= 0 && (moves || walker?.reached == reached)) left else reachedAt)
    }
    var walk by remember { mutableStateOf<TownWalk?>(null) }
    val going = remember { Animatable(0f) }
    val currentOnWalker by rememberUpdatedState(onWalker)

    /** Walks the engineer to the plot at [index], then does [then]; at once when nothing moves. */
    fun walkTo(
        index: Int,
        then: () -> Unit,
    ) {
        if (walk != null) return
        if (!moves || index == standing || standing < 0) {
            standing = index
            onWalker(TownWalker(slots[index].id, reached))
            then()
        } else {
            walk = TownWalk(standing, index, then)
        }
    }
    // Back on the map after a level was passed: the engineer walks on to the plot reached now. Sent to
    // a level, from the tutorial's end or a level's Next, they walk to it and it opens.
    // The plot of a level passed since the map was last shown, which the engineer stood at: it builds up
    // once, the finished building rising over its site, before the engineer walks on.
    val justBuilt =
        walker
            ?.takeIf { moves && it.reached != reached }
            ?.let { w -> buildings.firstOrNull { it.level.id == w.at && it.stars > 0 }?.level?.id }
    var buildingUp by remember { mutableStateOf(justBuilt) }
    val rise = remember { Animatable(if (justBuilt == null) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (buildingUp != null) {
            rise.animateTo(1f, tween(BUILD_UP_MILLIS, easing = FastOutSlowInEasing))
            buildingUp = null
        }
        val target = slots.indexOfFirst { it.id == opensOnArrival }
        val next = (slots.getOrNull(target) as? MapSlot.Building)?.building?.takeIf { it.open }
        if (opensOnArrival != null) onArrived()
        if (next != null) {
            walkTo(target, next.onOpen)
            return@LaunchedEffect
        }
        val passedOn = walker != null && walker.reached != reached
        if (passedOn && moves && reachedAt >= 0 && standing >= 0 && standing != reachedAt) {
            walk = TownWalk(standing, reachedAt, null)
        } else {
            if (reachedAt >= 0 && (walker == null || passedOn)) standing = reachedAt
            if (standing >= 0) currentOnWalker(TownWalker(slots[standing].id, reached))
        }
    }
    LaunchedEffect(walk) {
        val w = walk ?: return@LaunchedEffect
        going.snapTo(0f)
        val stops = roads.route(w.from, w.to).size - 1
        val millis = w.millis ?: (stops * WALK_MILLIS_A_STOP).coerceIn(SHORTEST_WALK, LONGEST_WALK)
        going.animateTo(1f, tween(millis, easing = LinearEasing))
        standing = w.to
        going.snapTo(0f)
        walk = null
        currentOnWalker(TownWalker(slots[w.to].id, reached))
        w.then?.invoke()
    }
    // The player walks the engineer: one stop at a time along a road, past the chapters' signs, and
    // into the place they stand at when it can be entered. Nothing answers while a walk or a build-up runs.
    val idle = walk == null && buildingUp == null
    var stepped by remember { mutableIntStateOf(0) }
    // Whether the main road runs to the right, for the arrow keys: set as the map is laid out.
    val lyingNow = remember { BooleanArray(1) { true } }

    // The board of places to go to at once, from the header.
    var choosing by remember { mutableStateOf(goToOpen) }

    fun step(way: TownWay) {
        if (!idle || choosing) return
        val next = roads.next(standing, way) ?: return
        stepped++
        walkTo(next) {}
    }

    /**
     * Sends the engineer at once to the place at [index]: a short run along the roads, whatever the way,
     * and the map comes along; at once with less motion. Nothing is gone into on arrival.
     */
    fun travelTo(index: Int) {
        choosing = false
        if (!idle || index < 0) return
        if (!moves || standing < 0 || index == standing) {
            standing = index
            onWalker(TownWalker(slots[index].id, reached))
            stepped++
        } else {
            walk = TownWalk(standing, index, null, TRAVEL_MILLIS)
        }
    }

    fun placeAt(place: TownPlace): Int = slots.indexOfFirst { (it as? MapSlot.Place)?.place == place }
    val enterable = slots.getOrNull(standing)?.takeIf { idle }?.let(::entranceOf)
    // A locked place the engineer stands at says, instead of a way in, how much experience it still needs.
    val lockedHere =
        slots.getOrNull(standing)?.takeIf { idle && enterable == null }?.let { xpNeededAt(it, freeSiteXpNeeded) }

    fun enter() {
        val entrance = enterable ?: return
        walkTo(standing, entrance)
    }

    /**
     * The places the board offers, those the town has: the real home, the next project (the first open
     * level not passed yet), the free site, saying what it needs while locked, and the training site.
     */
    @Composable
    fun travelChoices(): List<TravelChoice> {
        val here = stringResource(Res.string.game_map_here)
        val home = placeAt(TownPlace.OWN_HOME)
        val free = placeAt(TownPlace.FREE_SITE)
        val training = placeAt(TownPlace.TRAINING_SITE)
        val project = buildings.firstOrNull { it.open && it.stars == 0 } ?: buildings.lastOrNull { it.open }
        val projectAt = slots.indexOfFirst { it.id == project?.level?.id }
        val freeLocked = (slots.getOrNull(free) as? MapSlot.Place)?.locked == true

        fun lineAt(
            index: Int,
            line: String?,
        ): String? = if (index == standing) listOfNotNull(line, here).joinToString(" · ") else line
        return listOfNotNull(
            TravelChoice(
                TownPlace.OWN_HOME.id,
                stringResource(Res.string.game_town_own_home) + " · " + stringResource(Res.string.game_town_ai_vision),
                lineAt(home, null),
                locked = false,
            ) { travelTo(home) }.takeIf { home >= 0 },
            project?.takeIf { projectAt >= 0 }?.let {
                val named =
                    it.title?.takeIf { title -> title.isNotBlank() }?.let { title ->
                        stringResource(Res.string.game_map_plot, it.level.number, title)
                    } ?: stringResource(Res.string.game_map_level, it.level.number)
                TravelChoice(
                    NEXT_PROJECT_CHOICE,
                    stringResource(Res.string.game_map_go_next),
                    lineAt(projectAt, named),
                    locked = false,
                ) { travelTo(projectAt) }
            },
            TravelChoice(
                TownPlace.FREE_SITE.id,
                stringResource(Res.string.game_mode_free),
                lineAt(
                    free,
                    if (freeLocked) stringResource(Res.string.game_xp_needs, freeSiteXpNeeded, experience) else null,
                ),
                locked = freeLocked,
            ) { travelTo(free) }.takeIf { free >= 0 },
            TravelChoice(
                TownPlace.TRAINING_SITE.id,
                stringResource(Res.string.game_town_training_site),
                lineAt(training, null),
                locked = false,
            ) { travelTo(training) }.takeIf { training >= 0 },
        )
    }
    val focus = remember { FocusRequester() }
    // The map has the keys, and has them back once the board of places is put away.
    LaunchedEffect(choosing) { if (!choosing) runCatching { focus.requestFocus() } }
    Column(
        modifier
            .fillMaxSize()
            .background(colors.ground)
            .onPreviewKeyEvent { event ->
                // Escape puts the board of places away; H sends the engineer home.
                if (event.key == Key.Escape && choosing) {
                    if (event.type == KeyEventType.KeyDown) choosing = false
                    return@onPreviewKeyEvent true
                }
                if (event.key == Key.H && placeAt(TownPlace.OWN_HOME) >= 0) {
                    if (event.type == KeyEventType.KeyDown) travelTo(placeAt(TownPlace.OWN_HOME))
                    return@onPreviewKeyEvent true
                }
                // The arrows walk the engineer the way they point, even while a plot has the focus.
                val way = townWayOf(event.key, lyingNow[0]) ?: return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) step(way)
                true
            }.onKeyEvent { event ->
                // Enter and Space go into the place the engineer stands at, when nothing focused took them.
                val opens = event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar
                if (opens && event.type == KeyEventType.KeyDown) enter()
                opens
            }.focusRequester(focus)
            .focusable()
            .testTag(GAME_MAP_TAG),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            // Closer together on a phone, where the back, the title, Go to and the scores share little room.
            horizontalArrangement = Arrangement.spacedBy(if (wide) Spacing.Md else Spacing.Sm),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(colors.skyTop)
                    // The sky runs under the status bar; the signs stay below it and clear of a notch.
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    ).padding(horizontal = if (wide) Spacing.Xl else Spacing.Lg, vertical = Spacing.Sm),
        ) {
            if (onBack != null) GameBackButton(onBack)
            Text(
                text = stringResource(Res.string.game_map_title),
                style = if (wide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = colors.signText,
                modifier =
                    Modifier
                        .testTag(GAME_MAP_TITLE_TAG)
                        .then(
                            if (onSkipAhead == null) {
                                Modifier
                            } else {
                                Modifier.pointerInput(
                                    onSkipAhead,
                                ) { detectTapGestures(onLongPress = { onSkipAhead() }) }
                            },
                        ).signboard()
                        .padding(horizontal = Spacing.Md, vertical = Spacing.Xxs),
            )
            Box(Modifier.weight(1f))
            GoToButton(compact = !wide, onClick = { if (idle) choosing = !choosing })
            // The stars and the experience, side by side in a wide window; one over the other in a narrow one.
            val scoreStyle = if (wide) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge
            val xpWords = stringResource(Res.string.game_xp_description, experience)
            val scores: @Composable () -> Unit = {
                Text(
                    text = "★ ${buildings.sumOf { it.stars }} / ${buildings.size * STARS_A_LEVEL}",
                    style = scoreStyle,
                    fontWeight = FontWeight.Bold,
                    color = colors.signText,
                    maxLines = 1,
                    modifier = Modifier.signboard().padding(horizontal = Spacing.Md, vertical = Spacing.Xxs),
                )
                Text(
                    text = stringResource(Res.string.game_xp, experience),
                    style = scoreStyle,
                    fontWeight = FontWeight.Bold,
                    color = colors.signText,
                    maxLines = 1,
                    modifier =
                        Modifier
                            .testTag(GAME_MAP_XP_TAG)
                            .semantics { contentDescription = xpWords }
                            .signboard()
                            .padding(horizontal = Spacing.Md, vertical = Spacing.Xxs),
                )
            }
            if (wide) {
                scores()
            } else {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                ) { scores() }
            }
        }
        // The ground runs under the gesture bar; the arrows and Enter stay above it.
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                ),
        ) {
            val lying = maxWidth >= maxHeight
            lyingNow[0] = lying
            val density = LocalDensity.current
            // The main road runs through a band of the town as wide as the window is across it; the side
            // street leaves it at the crossroads, at a right angle, into the player's neighbourhood beyond.
            val across = if (lying) maxHeight else maxWidth
            val road = across / 2
            val withSide = crossroadsAt != null
            val scroll = rememberScrollState()
            val sideScroll = rememberScrollState()
            // How far the plots stand to either side of the middle of the path.
            val lane = ((across - PLOT_HEIGHT) / 2 - LANE_EDGE).coerceIn(0.dp, MOST_LANE)
            // Where the crossroads stands along the main road: up a climb, high enough that its signpost is
            // not under the arrows at the bottom of the window.
            val crossForward = if (lying) CROSS_ALONG_STREET else CROSS_UP_CLIMB

            /** How far along the main road the [j]th thing on it stands. */
            fun mainForward(j: Int): Dp =
                if (withSide) crossForward + PLOT_STEP * (j + 1) else WORLD_MARGIN + PLOT_STEP * j + PLOT_STEP / 2
            val along = mainForward(mainSlots.size - 1) + PLOT_STEP / 2 + WORLD_MARGIN
            // How much room a place takes along the roads and across them.
            val placeAlong = if (lying) PLOT_WIDTH else PLOT_HEIGHT
            val placeAcross = if (lying) PLOT_HEIGHT else PLOT_WIDTH
            // Where the main road's plots and signs end across it, and the neighbourhood begins.
            val mainEdge = road + lane + placeAcross / 2
            val streetHalf = PLOT_STEP * (ROAD_HALF + KERB)
            // The places of the side street stand side by side along it, on the side the levels lie.
            val sideForward = crossForward + streetHalf + SIDE_GAP + placeAlong / 2

            fun sideAcross(k: Int): Dp = mainEdge + SIDE_GAP + placeAcross / 2 + (placeAcross + SIDE_GAP) * k
            val streetEnd = if (withSide) sideAcross(sidePlaces.size - 1) + placeAcross / 2 else road
            val wholeAcross = if (withSide) maxOf(across, streetEnd + PLOT_STEP * TURN + WORLD_MARGIN) else across

            /** A point [forward] along the main road and [side] across it, on the screen. */
            fun screen(
                forward: Dp,
                side: Dp,
            ): DpOffset = if (lying) DpOffset(forward, side) else DpOffset(side, along - forward)

            /** How far along the main road, on the screen, [point] is; and how far across it. */
            fun alongOf(point: DpOffset): Dp = if (lying) point.x else point.y

            fun acrossOf(point: DpOffset): Dp = if (lying) point.y else point.x

            /** Where the middle of what stands at [index] is, on the screen. */
            fun place(index: Int): DpOffset {
                if (index == crossroadsAt) return screen(crossForward, road)
                if (roads.onSideStreet(index)) return screen(sideForward, sideAcross(index))
                val j = index - mainStart
                // The plots, and the chapters' signs, stand to either side of the road in turn.
                return screen(mainForward(j), road + lane * (if (j % 2 == 0) 1 else -1) * (if (lying) 1 else -1))
            }

            /**
             * Where the engineer's feet are by the place at [index], on the screen: on the road just before it
             * along a street; on a climb, at the side of its site nearer the road. At the crossroads, in the
             * middle of it.
             */
            fun spot(index: Int): DpOffset {
                val centre = place(index)
                val crossing = screen(crossForward, road)
                return when {
                    index == crossroadsAt -> {
                        DpOffset(crossing.x, crossing.y + ROAD_FEET)
                    }

                    // On the side street, which runs down: on it, by the foot of the site.
                    roads.onSideStreet(index) && lying -> {
                        DpOffset(crossing.x, centre.y - PLOT_HEIGHT / 2 + FLAG_HEIGHT + SITE_HEIGHT)
                    }

                    // On the side street, which runs to the right: on it, just before the place.
                    roads.onSideStreet(index) -> {
                        DpOffset(centre.x - PLOT_WIDTH / 2 - ENGINEER_WIDTH * 0.3f, crossing.y + ROAD_FEET)
                    }

                    lying -> {
                        DpOffset(centre.x - PLOT_STEP / 2, road + ROAD_FEET)
                    }

                    else -> {
                        val toRoad = if (centre.x > road) -1 else 1
                        DpOffset(
                            centre.x + (PLOT_WIDTH / 2 + ENGINEER_WIDTH * 0.2f) * toRoad,
                            centre.y - PLOT_HEIGHT / 2 + FLAG_HEIGHT + SITE_HEIGHT,
                        )
                    }
                }
            }

            /**
             * Where the scroll across the main road should be with the engineer at [index]: on the main road
             * none; down the side street, enough to show the whole place and the engineer by it.
             */
            fun acrossFor(index: Int): Dp {
                if (!roads.onSideStreet(index)) return 0.dp
                val middle = acrossOf(place(index))
                val feet = acrossOf(spot(index)) - if (lying) ENGINEER_HEIGHT else ENGINEER_WIDTH / 2
                val near = minOf(middle - placeAcross / 2, feet)
                return (middle + placeAcross / 2 + START_MARGIN - across)
                    .coerceAtMost(near - START_MARGIN)
                    .coerceAtLeast(0.dp)
            }
            val window = if (lying) maxWidth else maxHeight
            val edge = minOf(PLOT_STEP, window / 3)

            /** Where the scroll should be for [at], along the path, to stand well inside the window. */
            fun scrollFor(at: Dp): Int {
                val now = with(density) { scroll.value.toDp() }
                val target =
                    when {
                        at < now + edge -> at - edge
                        at > now + window - edge -> at - window + edge
                        else -> now
                    }
                return with(density) { target.roundToPx() }.coerceIn(0, scroll.maxValue)
            }

            /** Whether [index] is in the player's own neighbourhood: at the crossroads or down the side street. */
            fun atHome(index: Int): Boolean = index >= 0 && (index == crossroadsAt || roads.onSideStreet(index))
            // With the engineer in their own neighbourhood, the map shows the start of the main road, with the
            // crossroads and its signpost above the arrows, and as far down the side street as they stand.
            LaunchedEffect(standing, walk == null, lying) {
                if (walk != null || !atHome(standing)) return@LaunchedEffect
                val start = with(density) { (if (lying) 0.dp else along - window).roundToPx() }.coerceAtLeast(0)
                val sideways = with(density) { acrossFor(standing).roundToPx() }
                if (moves) {
                    launch { scroll.animateScrollTo(start) }
                    sideScroll.animateScrollTo(sideways)
                } else {
                    scroll.scrollTo(start)
                    sideScroll.scrollTo(sideways)
                }
            }
            // Elsewhere it opens with the plot the player has reached in the middle of the window; when that
            // plot is in view from the start of the road, it opens at the start, the crossroads with it.
            LaunchedEffect(lying, reached) {
                if (atHome(standing)) return@LaunchedEffect
                val index = slots.indexOfFirst { it.id == reached }.coerceAtLeast(0)
                val at = alongOf(place(index))
                val end = along - window
                val target =
                    when {
                        lying && at + PLOT_WIDTH / 2 + START_MARGIN <= window -> 0.dp
                        !lying && at - PLOT_HEIGHT / 2 - START_MARGIN >= end -> end
                        else -> at - window / 2
                    }
                scroll.scrollTo(with(density) { target.roundToPx() }.coerceAtLeast(0))
            }
            // While the engineer walks the map follows them, along the road and down the side street, so they
            // stay in view.
            val following = walk
            LaunchedEffect(following, lying) {
                val w = following ?: return@LaunchedEffect
                val route = roads.route(w.from, w.to)
                val points = route.map { spot(it).toOffset() }
                val sideways = route.map { acrossFor(it).value }
                snapshotFlow { if (standing == w.to) 1f else going.value }.collect { t ->
                    val at = walkPoint(points, t)
                    scroll.scrollTo(scrollFor((if (lying) at.x else at.y).dp))
                    sideScroll.scrollTo(with(density) { walkValue(points, sideways, t).dp.roundToPx() })
                }
            }
            // A step taken at once, with less motion: the map comes along to where the engineer now stands.
            LaunchedEffect(stepped) {
                if (stepped > 0 && walk == null && standing >= 0 && !atHome(standing)) {
                    val target = scrollFor(alongOf(spot(standing)))
                    if (moves) {
                        launch { scroll.animateScrollTo(target) }
                        sideScroll.animateScrollTo(0)
                    } else {
                        scroll.scrollTo(target)
                        sideScroll.scrollTo(0)
                    }
                }
            }
            var seconds by remember { mutableStateOf(0f) }
            if (animated) {
                LaunchedEffect(Unit) {
                    // An endless animation: tests stop it, so they can wait for the screen to settle.
                    val start = withInfiniteAnimationFrameNanos { it }
                    while (true) seconds = withInfiniteAnimationFrameNanos { (it - start) / NANOS_IN_A_SECOND }
                }
            }
            // The map scrolls along the main road, and inside that across it, down the side street. The window
            // onto it is one place that scrolls both ways at once, to drag and for whatever brings a place into
            // view: each scroll alone would move only its own way.
            val sideways = if (lying) Orientation.Vertical else Orientation.Horizontal
            Box(
                Modifier
                    .fillMaxSize()
                    .semantics {
                        val alongRange = ScrollAxisRange({ scroll.value.toFloat() }, { scroll.maxValue.toFloat() })
                        val acrossRange =
                            ScrollAxisRange({ sideScroll.value.toFloat() }, { sideScroll.maxValue.toFloat() })
                        horizontalScrollAxisRange = if (lying) alongRange else acrossRange
                        verticalScrollAxisRange = if (lying) acrossRange else alongRange
                        scrollBy { x, y ->
                            val along = scroll.dispatchRawDelta(if (lying) x else y)
                            val across = sideScroll.dispatchRawDelta(if (lying) y else x)
                            along != 0f || across != 0f
                        }
                    }.scrollable(sideScroll, sideways)
                    .then(if (lying) Modifier.horizontalScroll(scroll) else Modifier.verticalScroll(scroll)),
            ) {
                // Across, the scroll only lays the map out: its dragging and its semantics are the window's.
                Box(
                    if (lying) {
                        Modifier.fillMaxHeight().verticalScroll(sideScroll, enabled = false)
                    } else {
                        Modifier.fillMaxWidth().horizontalScroll(sideScroll, enabled = false)
                    },
                ) {
                    Box(if (lying) Modifier.size(along, wholeAcross) else Modifier.size(wholeAcross, along)) {
                        val centres = slots.indices.map(::place)
                        // Along the main road: the crossroads at its start, then each chapter's sign and plots.
                        val onMain = listOfNotNull(crossroadsAt) + (mainStart until slots.size)
                        // Each chapter of the story is a neighbourhood of the town, from its sign on; the player's own
                        // neighbourhood is the one before the first.
                        val hoods = onMain.map { index -> slots.take(index + 1).count { it is MapSlot.Chapter } }
                        val street =
                            crossroadsAt?.let {
                                val far = screen(sideForward + placeAlong / 2 + SIDE_GAP, road)
                                TownSideStreet(
                                    at = alongOf(centres[it]),
                                    end = streetEnd,
                                    edge = mainEdge + SIDE_GAP / 2,
                                    far = alongOf(far),
                                    places =
                                        sidePlaces.indices.map { k ->
                                            alongOf(centres[k]) to acrossOf(centres[k])
                                        },
                                )
                            }
                        // The land and the roads: a picture of what the plots already say.
                        Canvas(Modifier.matchParentSize().clearAndSetSemantics { }) {
                            drawTown(
                                lying = lying,
                                colors = colors,
                                road = road.toPx(),
                                along = onMain.map { alongOf(centres[it]).toPx() },
                                side = onMain.map { acrossOf(centres[it]).toPx() },
                                hood = hoods,
                                drive = onMain.map { slots[it] is MapSlot.Building },
                                step = PLOT_STEP.toPx(),
                                band = across.toPx(),
                                street = street?.toPx(this),
                            )
                        }
                        slots.forEachIndexed { index, slot ->
                            val centre = centres[index]
                            if (slot is MapSlot.Chapter) {
                                ChapterSign(
                                    card = slot.card,
                                    modifier =
                                        Modifier
                                            .offset(centre.x - CHAPTER_WIDTH / 2, centre.y - CHAPTER_HEIGHT / 2)
                                            .testTag(GAME_CHAPTER_TAG + slot.opens),
                                )
                                return@forEachIndexed
                            }
                            if (slot is MapSlot.Crossroads) {
                                // At the corner where the side street leaves the main road: a signpost that
                                // says where each goes.
                                val corner = streetHalf + SIGNPOST_GAP
                                CrossroadsSign(
                                    lying = lying,
                                    modifier =
                                        Modifier
                                            .offset(
                                                if (lying) centre.x - corner - SIGNPOST_WIDTH else centre.x + corner,
                                                centre.y + corner,
                                            ).width(SIGNPOST_WIDTH)
                                            .testTag(GAME_MAP_CROSSROADS_TAG),
                                )
                                return@forEachIndexed
                            }
                            val x = centre.x - PLOT_WIDTH / 2
                            val y = centre.y - PLOT_HEIGHT / 2
                            val isReached = slot.id == reached
                            // The plot the player has reached hops: up quickly, down, and a short rest. The clock is
                            // read in the plot's own layer, so a hop moves it and redraws nothing else.
                            val hops = isReached && animated
                            val placed =
                                Modifier.offset(x, y).then(
                                    if (hops) {
                                        Modifier.graphicsLayer {
                                            translationY = hopAt(
                                                seconds,
                                            ) * density.density
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                            when (slot) {
                                is MapSlot.Building -> {
                                    val building = slot.building
                                    Plot(
                                        id = building.level.id,
                                        number = building.level.number,
                                        title = building.title,
                                        stars = building.stars,
                                        open = building.open,
                                        xpNeeded = building.xpNeeded,
                                        experience = experience,
                                        reached = isReached,
                                        onOpen = { walkTo(index, building.onOpen) },
                                        onLocked = { if (idle) walkTo(index) {} },
                                        lesson = building.lesson,
                                        picture = { m ->
                                            val level = building.level
                                            TownPlotPicture(
                                                plotStateOf(building.open, building.stars),
                                                level.id,
                                                bays = level.grid.xs.size - 1,
                                                storeys = level.grid.levels,
                                                look = finishedLookOf(level.id),
                                                modifier = m,
                                                rise = if (buildingUp == level.id) ({ rise.value }) else null,
                                            ) { BuildingPicture(level, it) }
                                        },
                                        modifier = placed,
                                    )
                                }

                                is MapSlot.Place -> {
                                    PlaceOnTheRoad(
                                        place = slot.place,
                                        locked = slot.locked,
                                        xpNeeded = freeSiteXpNeeded,
                                        experience = experience,
                                        onOpen = {
                                            if (!slot.locked) {
                                                walkTo(index, slot.onOpen)
                                            } else if (idle) {
                                                walkTo(index) {}
                                            }
                                        },
                                        modifier = placed,
                                    )
                                }

                                is MapSlot.Chapter, MapSlot.Crossroads -> {}
                            }
                        }
                        // The engineer the player is, by the plot they stand at, or on the way between two along the
                        // roads. Where they are is read while placing and drawing them, so a walk moves them and
                        // redraws nothing else.
                        val walking = walk
                        if (standing >= 0 || walking != null) {
                            val stops = if (walking == null) listOf(standing) else roads.route(walking.from, walking.to)
                            val points = stops.map { spot(it).toOffset() }
                            val length = points.zipWithNext { a, b -> (b - a).getDistance() }.sum()
                            val dashing = walking?.millis != null

                            fun pose(): EngineerPose {
                                val t = going.value
                                val here = walkPoint(points, t)
                                // A step every so far along the way: the legs swing, the body bobs.
                                val stride = if (walking == null) 0f else sin(length * t / STEP_LENGTH * PI.toFloat())
                                // Facing the way they go across the screen.
                                val ahead = walkPoint(points, (t + LOOK_AHEAD).coerceAtMost(1f))
                                return EngineerPose(here, stride, walking != null && ahead.x < here.x)
                            }
                            Engineer(
                                Modifier
                                    .offset {
                                        val at = pose().feet
                                        IntOffset(
                                            (at.x.dp - ENGINEER_WIDTH / 2).roundToPx(),
                                            (at.y.dp - ENGINEER_HEIGHT).roundToPx(),
                                        )
                                    }.size(ENGINEER_WIDTH, ENGINEER_HEIGHT)
                                    .graphicsLayer {
                                        val now = pose()
                                        translationY = -abs(now.stride) * BOB * density.density
                                        scaleX = if (now.facesLeft) -1f else 1f
                                        // Sent somewhere at once, they dash: faint on the way, whole on arriving.
                                        if (dashing) alpha = 1f - TRAVEL_FADE * sin(PI.toFloat() * going.value)
                                    }.testTag(GAME_MAP_ENGINEER_TAG),
                                stride = { pose().stride },
                            )
                        }
                    }
                }
            }
            // The firm's senior, on a new player's first day: whether they want to learn the basics first.
            val training = slots.indexOfFirst { (it as? MapSlot.Place)?.place == TownPlace.TRAINING_SITE }
            if (askTraining && training >= 0 && buildingUp == null) {
                TrainingQuestion(
                    onYes = {
                        onTrainingAnswer(true)
                        walkTo(training, (slots[training] as MapSlot.Place).onOpen)
                    },
                    onNo = { onTrainingAnswer(false) },
                    modifier = Modifier.align(Alignment.TopCenter).padding(Spacing.Md),
                )
            }
            WalkControls(
                lying = lying,
                ways =
                    TownWay.entries
                        .filter { roads.next(standing, it) != null }
                        .associateWith { way -> { step(way) } },
                entering = enterable?.let { slots[standing] },
                onEnter = ::enter,
                lockedNeeds = lockedHere,
                experience = experience,
                modifier = Modifier.matchParentSize(),
            )
            if (choosing) {
                GoToBoard(choices = travelChoices(), onClose = { choosing = false })
            }
        }
        GameNoticeLine()
    }
}

/**
 * The experience a locked level or free site at [slot] needs, the free site's being [freeSiteXpNeeded];
 * null for a place that is open, and for a chapter's sign.
 */
private fun xpNeededAt(
    slot: MapSlot,
    freeSiteXpNeeded: Int,
): Int? =
    when (slot) {
        is MapSlot.Building -> slot.building.xpNeeded.takeIf { !slot.building.open }
        is MapSlot.Place -> freeSiteXpNeeded.takeIf { slot.locked }
        is MapSlot.Chapter, MapSlot.Crossroads -> null
    }

/** What going into [slot] does: the way into an open level, the home or an open free site; null for the rest. */
private fun entranceOf(slot: MapSlot): (() -> Unit)? =
    when (slot) {
        is MapSlot.Building -> slot.building.onOpen.takeIf { slot.building.open }
        is MapSlot.Place -> slot.onOpen.takeIf { !slot.locked }
        is MapSlot.Chapter, MapSlot.Crossroads -> null
    }

/**
 * The player's own controls over the map: a pad of arrows at the bottom corner that walk the engineer one
 * stop the way each points, and beside it a button that goes into the place [entering] that they stand at.
 * Only the arrows of the [ways] open from where they stand show: along the main road back and forward; at
 * the crossroads forward and into the side street; along the side street back to the crossroads and on.
 * At a place still locked, [lockedNeeds] is the experience it needs: in place of the way in, a sign says
 * that more experience is needed, and how much.
 */
@Composable
private fun WalkControls(
    lying: Boolean,
    ways: Map<TownWay, () -> Unit>,
    entering: MapSlot?,
    onEnter: () -> Unit,
    modifier: Modifier = Modifier,
    lockedNeeds: Int? = null,
    experience: Int = 0,
) {
    BoxWithConstraints(modifier.padding(Spacing.Lg)) {
        // The way in stands in the middle when there is room for it between the pad and its mirror image.
        val roomy = maxWidth >= (PAD_WIDTH + Spacing.Md) * 2 + ENTER_ROOM
        val signAt = if (roomy) Alignment.BottomCenter else Alignment.BottomStart
        val signPadding =
            if (roomy) {
                Modifier.padding(horizontal = PAD_WIDTH + Spacing.Md)
            } else {
                Modifier.padding(end = PAD_WIDTH + Spacing.Md)
            }
        if (lockedNeeds != null) {
            NeedsExperienceSign(
                needed = lockedNeeds,
                experience = experience,
                modifier =
                    Modifier
                        .align(signAt)
                        .then(signPadding)
                        .testTag(GAME_MAP_LOCKED_TAG),
            )
        }
        Box(Modifier.align(Alignment.BottomEnd).size(PAD_WIDTH, PAD_HEIGHT)) {
            for ((way, onClick) in ways) {
                val degrees = way.degrees(lying)
                // Each arrow in its place of a plus: the way it points from the middle.
                val (column, row) =
                    when (degrees) {
                        ARROW_RIGHT -> 2 to 1
                        ARROW_DOWN -> 1 to 2
                        ARROW_LEFT -> 0 to 1
                        else -> 1 to 0
                    }
                WalkButton(
                    description = stringResource(walkWords(way)),
                    degrees = degrees,
                    onClick = onClick,
                    modifier =
                        Modifier
                            .offset(PAD_CELL_WIDTH * column, PAD_CELL_HEIGHT * row)
                            .testTag(walkTag(way)),
                )
            }
        }
        if (entering != null) {
            val name =
                when (entering) {
                    is MapSlot.Building -> {
                        entering.building.title?.takeIf { it.isNotBlank() }
                            ?: stringResource(Res.string.game_map_level, entering.building.level.number)
                    }

                    is MapSlot.Place -> {
                        when (entering.place) {
                            TownPlace.OWN_HOME -> stringResource(Res.string.game_town_own_home)
                            TownPlace.FREE_SITE -> stringResource(Res.string.game_mode_free)
                            TownPlace.TRAINING_SITE -> stringResource(Res.string.game_town_training_site)
                        }
                    }

                    is MapSlot.Chapter -> {
                        entering.card.title
                    }

                    MapSlot.Crossroads -> {
                        stringResource(Res.string.game_map_neighbourhood)
                    }
                }
            GameButton(
                text = stringResource(Res.string.game_map_enter, name),
                onClick = onEnter,
                kind = GameButtonKind.ACTION,
                modifier =
                    Modifier
                        .align(signAt)
                        .then(signPadding)
                        .testTag(GAME_MAP_ENTER_TAG),
            )
        }
    }
}

/** What the arrow of [way] says it does, to whoever cannot see it. */
private fun walkWords(way: TownWay): StringResource =
    when (way) {
        TownWay.MAIN_FORWARD -> Res.string.game_map_walk_forward
        TownWay.MAIN_BACK -> Res.string.game_map_walk_back
        TownWay.SIDE_IN -> Res.string.game_map_walk_side
        TownWay.SIDE_OUT -> Res.string.game_map_walk_side_back
    }

/** The test tag of the arrow of [way]. */
private fun walkTag(way: TownWay): String =
    when (way) {
        TownWay.MAIN_FORWARD -> GAME_MAP_WALK_FORWARD_TAG
        TownWay.MAIN_BACK -> GAME_MAP_WALK_BACK_TAG
        TownWay.SIDE_IN -> GAME_MAP_WALK_SIDE_TAG
        TownWay.SIDE_OUT -> GAME_MAP_WALK_SIDE_BACK_TAG
    }

/**
 * The signpost at the crossroads, by the corner where the side street leaves the main road: one arm that
 * points along the main road to the building sites, one that points down the side street, or along it up
 * a climb, to the player's own neighbourhood.
 */
@Composable
private fun CrossroadsSign(
    lying: Boolean,
    modifier: Modifier = Modifier,
) {
    val sites = stringResource(Res.string.game_map_sites)
    val home = stringResource(Res.string.game_map_neighbourhood)
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$home. $sites" },
    ) {
        SignpostArm(home, TownWay.SIDE_IN.degrees(lying))
        SignpostArm(sites, TownWay.MAIN_FORWARD.degrees(lying))
    }
}

/** One arm of the signpost: a board with its [words] and an arrow pointing [degrees] clockwise from the right. */
@Composable
private fun SignpostArm(
    words: String,
    degrees: Float,
) {
    val colors = gameColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier =
            Modifier
                .fillMaxWidth()
                .signboard()
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
    ) {
        Text(
            text = words,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.signText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Canvas(Modifier.size(SIGNPOST_ARROW).clearAndSetSemantics { }) {
            rotate(degrees) {
                val reach = size.minDimension * 0.42f
                val centre = Offset(size.width / 2, size.height / 2)
                val arrow =
                    Path().apply {
                        moveTo(centre.x + reach, centre.y)
                        lineTo(centre.x - reach * ARROW_BACK, centre.y - reach)
                        lineTo(centre.x - reach * ARROW_BACK, centre.y + reach)
                        close()
                    }
                drawPath(arrow, colors.action)
                drawPath(arrow, colors.ink, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * A big arrow of the game, a slab like its other buttons that sinks while pressed, pointing [degrees]
 * clockwise from the right. With no [onClick] it is faint and does nothing.
 */
@Composable
private fun WalkButton(
    description: String,
    degrees: Float,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val sounds = LocalGameSounds.current
    val enabled = onClick != null
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sunk = if (pressed && enabled) WALK_DEPTH else 0.dp
    val shape = RoundedCornerShape(WALK_CORNER)
    val shade = if (enabled) 1f else WALK_OFF
    Box(
        modifier
            .size(WALK_BUTTON, WALK_BUTTON + WALK_DEPTH)
            .alpha(shade)
            .semantics { contentDescription = description }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                sounds.play(SoundCue.TAP)
                onClick?.invoke()
            },
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .size(WALK_BUTTON)
                .background(colors.buttonSide, shape)
                .border(2.dp, colors.ink, shape),
        )
        Canvas(
            Modifier
                .offset(y = sunk)
                .size(WALK_BUTTON)
                .clip(shape)
                .background(colors.button)
                .border(2.dp, colors.ink, shape),
        ) {
            rotate(degrees) {
                val reach = size.minDimension * ARROW_REACH
                val centre = Offset(size.width / 2, size.height / 2)
                val arrow =
                    Path().apply {
                        moveTo(centre.x + reach, centre.y)
                        lineTo(centre.x - reach * ARROW_BACK, centre.y - reach)
                        lineTo(centre.x - reach * ARROW_BACK, centre.y + reach)
                        close()
                    }
                drawPath(arrow, colors.action)
                drawPath(arrow, colors.ink, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
            }
        }
    }
}

/** The point as dp values, for walking along a line of points. */
private fun DpOffset.toOffset(): Offset = Offset(x.value, y.value)

/** How the engineer stands at one moment: their feet on the map in dp, their [stride], and which way they face. */
private class EngineerPose(
    val feet: Offset,
    val stride: Float,
    val facesLeft: Boolean,
)

/** How high the plot reached is lifted [seconds] into its hopping: up quickly, down, and a short rest. */
private fun hopAt(seconds: Float): Float {
    val beat = seconds % HOP_EVERY
    return if (beat < HOP_TIME) -HOP * abs(sin(PI.toFloat() * beat / HOP_TIME)) else 0f
}

/** A walk of the engineer from the slot at [from] to the slot at [to], and what to do on arriving. */
private class TownWalk(
    val from: Int,
    val to: Int,
    val then: (() -> Unit)?,
    /** How long it takes, for a run sent from the header; null for a walk at the pace of its stops. */
    val millis: Int? = null,
)

/** What stands at one place along the path of the map. */
private sealed interface MapSlot {
    /** What it is called on the path: the id of a level, or of the chapter it opens. */
    val id: String

    /** The card of a chapter, before the plot of the level numbered [opens], the first of that chapter. */
    data class Chapter(
        val card: StoryCard,
        val opens: Int,
    ) : MapSlot {
        override val id: String get() = "chapter-$opens"
    }

    /** One of the town's own places, which are not levels: the training site, the player's home, or the free site. */
    data class Place(
        val place: TownPlace,
        val onOpen: () -> Unit,
        val locked: Boolean = false,
    ) : MapSlot {
        override val id: String get() = place.id
    }

    data class Building(
        val building: MapBuilding,
    ) : MapSlot {
        override val id: String get() = building.level.id
    }

    /** The crossroads at the start of the main road, where the side street to the player's places leaves it. */
    data object Crossroads : MapSlot {
        override val id: String get() = CROSSROADS_ID
    }
}

/** Where the engineer stands when left at the crossroads. */
internal const val CROSSROADS_ID = "crossroads"

/** A whole building on the map: its level, its name, the stars earned there, whether it is open, and the way in. */
class MapBuilding(
    val level: BuildingLevel,
    val title: String?,
    val stars: Int,
    val open: Boolean,
    /** The experience the level needs before it opens; said on its sign while it is locked. */
    val xpNeeded: Int = 0,
    /** What the level teaches, in a few words, shown under its stars once it is passed. */
    val lesson: String? = null,
    val onOpen: () -> Unit,
)

/** A whole building as the plot shows it: its grid seen from above, the ground under it and its footings. */
@Composable
internal fun BuildingPicture(
    level: BuildingLevel,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    // A picture of what the plot already says in words.
    Canvas(modifier.clearAndSetSemantics { }) {
        drawRect(colors.skyBottom)
        val grid = level.grid
        val width =
            grid.xs
                .last()
                .coerceAtLeast(1)
                .toFloat()
        val depth =
            grid.ys
                .last()
                .coerceAtLeast(1)
                .toFloat()
        val cell = minOf(size.width / (width + 2), size.height / (depth + 2))
        val left = (size.width - width * cell) / 2
        val top = (size.height - depth * cell) / 2

        fun at(
            x: Int,
            y: Int,
        ) = Offset(left + x * cell, top + (depth - y) * cell)
        drawRect(colors.grass, Offset(left - cell / 2, top - cell / 2), Size(width * cell + cell, depth * cell + cell))
        val line = (cell * 0.08f).coerceAtLeast(1.5f)
        for (x in grid.xs) drawLine(colors.ink, at(x, 0), at(x, grid.ys.last()), line)
        for (y in grid.ys) drawLine(colors.ink, at(0, y), at(grid.xs.last(), y), line)
        val footing = cell * 0.32f
        for (node in level.foundations) {
            val centre = at(grid.xs[node.i], grid.ys[node.j])
            drawRect(colors.foundation, centre - Offset(footing / 2, footing / 2), Size(footing, footing))
            drawRect(
                colors.ink,
                centre - Offset(footing / 2, footing / 2),
                Size(footing, footing),
                style = Stroke(line),
            )
        }
    }
}

/**
 * What a plot of the town shows as it stands: an empty lot, the site with its client by it, or the
 * building finished as [look] says, [bays] wide on [storeys] slabs. [site] draws the open site. While
 * [rise] is given the plot is building up: the finished building rises over its site from the ground,
 * as far as [rise] says, read while drawing.
 */
@Composable
private fun TownPlotPicture(
    state: PlotState,
    clientSeed: String,
    bays: Int,
    storeys: Int,
    look: FinishedLook,
    modifier: Modifier,
    rise: (() -> Float)? = null,
    site: @Composable (Modifier) -> Unit,
) {
    val client = clientLookOf(clientSeed)
    when {
        state == PlotState.PASSED && rise != null -> {
            Box(modifier.testTag(GAME_MAP_BUILDING_UP_TAG + clientSeed)) {
                SitePicture(client, Modifier.matchParentSize(), site)
                FinishedPicture(
                    bays,
                    storeys,
                    look,
                    client,
                    Modifier.matchParentSize().drawWithContent {
                        clipRect(top = size.height * (1f - rise())) { this@drawWithContent.drawContent() }
                    },
                )
            }
        }

        state == PlotState.LOCKED -> {
            LotPicture(modifier)
        }

        state == PlotState.OPEN -> {
            SitePicture(client, modifier, site)
        }

        else -> {
            FinishedPicture(bays, storeys, look, client, modifier)
        }
    }
}

/** The card of a chapter of the story: a wide sign by the road, with its title and its line, as tall as they need. */
@Composable
private fun ChapterSign(
    card: StoryCard,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        modifier =
            modifier
                .width(CHAPTER_WIDTH)
                .signboard()
                .semantics(mergeDescendants = true) { contentDescription = "${card.title}. ${card.line}" }
                .padding(Spacing.Md),
    ) {
        Text(card.title, style = GameType.title(), color = colors.signText, textAlign = TextAlign.Center)
        Text(
            text = card.line,
            style = GameType.body(),
            color = colors.signTextSoft,
            textAlign = TextAlign.Center,
        )
    }
}

internal const val GAME_CHAPTER_TAG = "game-chapter-"
internal const val GAME_MAP_TITLE_TAG = "game-map-title"
private val CHAPTER_WIDTH = 220.dp
private val CHAPTER_HEIGHT = 150.dp

/** The town's own places along the road, which are not levels. */
internal enum class TownPlace(
    val id: String,
) {
    /** The player's own home, where the professional mode begins. */
    OWN_HOME("own-home"),

    /** The free site, where the player builds what they like. */
    FREE_SITE("free-site"),

    /** The training site, where the tutorial is played, and played again: always open. */
    TRAINING_SITE("training-site"),
}

/**
 * One of the town's own places, laid out as a plot is: its picture, a post and its sign. It has no
 * stars and no number. A locked free site opens nothing; its picture and sign say how much experience opens it.
 */
@Composable
private fun PlaceOnTheRoad(
    place: TownPlace,
    locked: Boolean,
    xpNeeded: Int,
    experience: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .size(PLOT_WIDTH, PLOT_HEIGHT)
                .testTag(GAME_MAP_PLACE_TAG + place.id)
                .clip(RoundedCornerShape(PLOT_CORNER))
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) { if (!locked) role = Role.Button },
    ) {
        Box(Modifier.height(FLAG_HEIGHT))
        val frame =
            Modifier
                .size(PLOT_WIDTH, SITE_HEIGHT)
                .background(colors.groundDeep, RoundedCornerShape(PLOT_CORNER))
                .border(2.dp, colors.ink, RoundedCornerShape(PLOT_CORNER))
                .clip(RoundedCornerShape(PLOT_CORNER))
        when (place) {
            TownPlace.OWN_HOME -> OwnHomePlacePicture(frame)
            TownPlace.FREE_SITE -> FreeSitePlacePicture(locked, xpNeeded, experience, frame)
            TownPlace.TRAINING_SITE -> TrainingSitePlacePicture(frame)
        }
        Box(Modifier.width(POST_WIDTH).height(POST_HEIGHT).background(colors.ink))
        when (place) {
            TownPlace.OWN_HOME -> OwnHomePlaceCaption(Modifier.width(SIGN_WIDTH))
            TownPlace.FREE_SITE -> FreeSitePlaceCaption(locked, xpNeeded, experience, Modifier.width(SIGN_WIDTH))
            TownPlace.TRAINING_SITE -> TrainingSitePlaceCaption(Modifier.width(SIGN_WIDTH))
        }
    }
}

/** One plot of the map: the site of its level, and under it the sign with its number and stars. */
@Composable
private fun Plot(
    id: String,
    number: Int,
    title: String?,
    stars: Int,
    open: Boolean,
    xpNeeded: Int,
    experience: Int,
    reached: Boolean,
    onOpen: () -> Unit,
    onLocked: () -> Unit,
    picture: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    lesson: String? = null,
) {
    val needs = stringResource(Res.string.game_xp_needs, xpNeeded, experience)
    val more = stringResource(Res.string.game_xp_more)
    val named = stringResource(Res.string.game_map_plot, number, title.orEmpty())
    val earned = stringResource(Res.string.game_stars, stars)
    val here = stringResource(Res.string.game_map_here)
    val colors = gameColors()
    val words =
        if (open) {
            listOfNotNull(
                named,
                earned,
                here.takeIf { reached },
            ).joinToString(". ")
        } else {
            "$named. $more. $needs"
        }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .size(PLOT_WIDTH, PLOT_HEIGHT)
                .testTag(GAME_LEVEL_CARD_TAG + id)
                .clip(RoundedCornerShape(PLOT_CORNER))
                // A locked plot is walked to, where a sign says what it still needs.
                .clickable(onClick = if (open) onOpen else onLocked)
                .semantics(mergeDescendants = true) {
                    contentDescription = words
                    if (open) role = Role.Button
                },
    ) {
        // The mark over the plot the player has reached; the others keep the room so all plots line up.
        Box(Modifier.height(FLAG_HEIGHT), contentAlignment = Alignment.Center) {
            if (reached) {
                Text(
                    text = here,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.actionText,
                    modifier =
                        Modifier
                            .background(colors.action, RoundedCornerShape(FLAG_CORNER))
                            .border(2.dp, colors.ink, RoundedCornerShape(FLAG_CORNER))
                            .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
                )
            }
        }
        // The plot has ground of its own, so the path does not show through a site that is faded.
        Box(
            Modifier
                .size(
                    PLOT_WIDTH,
                    SITE_HEIGHT,
                ).background(colors.groundDeep, RoundedCornerShape(PLOT_CORNER))
                .border(2.dp, colors.ink, RoundedCornerShape(PLOT_CORNER)),
        ) {
            picture(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(PLOT_CORNER))
                    .alpha(if (open) 1f else LOCKED_ALPHA),
            )
            // A plot that is not open yet stands behind a fence, with a board on it: more experience is needed.
            if (!open) {
                Canvas(Modifier.matchParentSize()) { drawFence(colors) }
                Text(
                    text = more,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.signText,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = Spacing.Sm)
                            .signboard()
                            .padding(horizontal = Spacing.Xs, vertical = Spacing.Xxs),
                )
            }
        }
        // The sign: a board on a post, with the number of the level and what was earned there.
        Box(Modifier.width(POST_WIDTH).height(POST_HEIGHT).background(colors.ink))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .width(SIGN_WIDTH)
                    .signboard()
                    .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
        ) {
            Text(
                text = if (title.isNullOrBlank()) "$number" else "$number · $title",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.signText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (open) {
                Stars(stars, size = STAR_SIZE)
                // Once passed, what the level taught, in a few words.
                if (stars > 0 && !lesson.isNullOrBlank()) {
                    Text(
                        text = lesson,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.signTextSoft,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag(GAME_MAP_LESSON_TAG + id),
                    )
                }
            } else {
                Text(
                    text = needs,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.signTextSoft,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A fence across the front of a plot: posts and two rails. */
private fun DrawScope.drawFence(colors: GameColors) {
    val post = FENCE_POST.toPx()
    val top = size.height * FENCE_TOP
    val gap = size.width / FENCE_POSTS
    for (rail in listOf(FENCE_HIGH_RAIL, FENCE_LOW_RAIL)) {
        val y = top + (size.height - top) * rail
        drawLine(colors.loadBand, Offset(0f, y), Offset(size.width, y), post, StrokeCap.Round)
    }
    for (index in 0..FENCE_POSTS) {
        val x = (gap * index).coerceIn(post / 2, size.width - post / 2)
        drawLine(colors.load, Offset(x, top), Offset(x, size.height), post, StrokeCap.Round)
    }
}

private const val NANOS_IN_A_SECOND = 1_000_000_000f
private const val STARS_A_LEVEL = 3
private const val LOCKED_ALPHA = 0.45f
private const val HOP = 10f
private const val HOP_EVERY = 2.2f
private const val HOP_TIME = 0.7f
private const val FENCE_TOP = 0.45f
private const val FENCE_HIGH_RAIL = 0.3f
private const val FENCE_LOW_RAIL = 0.7f
private const val FENCE_POSTS = 6
private val PLOT_STEP = 204.dp
private val WORLD_MARGIN = 48.dp
private val PLOT_WIDTH = 168.dp
private val SITE_HEIGHT = 112.dp
private val FLAG_HEIGHT = 26.dp
private val POST_HEIGHT = 8.dp
private val PLOT_HEIGHT = 262.dp
private val LANE_EDGE = 12.dp
private val MOST_LANE = 120.dp
private val PLOT_CORNER = 14.dp
private val FLAG_CORNER = 8.dp
private val SIGN_WIDTH = 156.dp
private val POST_WIDTH = 8.dp
private val STAR_SIZE = 18.dp
private val FENCE_POST = 5.dp
private val ENGINEER_WIDTH = 48.dp
private val ROAD_FEET = 10.dp
private val START_MARGIN = 16.dp
private val ENGINEER_HEIGHT = 88.dp
private const val STEP_LENGTH = 26f
private const val BOB = 3f
private const val LOOK_AHEAD = 0.02f
private const val WALK_MILLIS_A_STOP = 420
private const val SHORTEST_WALK = 600
private const val LONGEST_WALK = 2400

/** How long a run sent from the header's Go to takes, however far it goes; and how faint the engineer gets on it. */
private const val TRAVEL_MILLIS = 700
private const val TRAVEL_FADE = 0.6f
private const val BUILD_UP_MILLIS = 900
private val WALK_BUTTON = 54.dp
private val WALK_DEPTH = 5.dp
private val WALK_CORNER = 14.dp
private const val WALK_OFF = 0.4f
private const val ARROW_REACH = 0.26f
private const val ARROW_BACK = 0.7f
private val PAD_CELL_WIDTH = WALK_BUTTON + 2.dp
private val PAD_CELL_HEIGHT = WALK_BUTTON + WALK_DEPTH + 1.dp
private val PAD_WIDTH = PAD_CELL_WIDTH * 3
private val PAD_HEIGHT = PAD_CELL_HEIGHT * 3
private val ENTER_ROOM = 200.dp

/** Where the crossroads stands along the main road, from its start: along a street, and up a climb. */
private val CROSS_ALONG_STREET = 196.dp
private val CROSS_UP_CLIMB = 340.dp

/** The room between the side street, the places along it and the main road's plots. */
private val SIDE_GAP = 16.dp

/** How far the side street runs past its last place, to turn round, in steps of the road. */
private const val TURN = 0.18f
private val SIGNPOST_WIDTH = 144.dp
private val SIGNPOST_GAP = 6.dp
private val SIGNPOST_ARROW = 14.dp

/**
 * The sign at the bottom of the map while the engineer stands at a place still locked: that more
 * experience is needed to build it, and how much is [needed] against the [experience] the player has.
 */
@Composable
private fun NeedsExperienceSign(
    needed: Int,
    experience: Int,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val more = stringResource(Res.string.game_xp_more)
    val needs = stringResource(Res.string.game_xp_needs, needed, experience)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
        modifier =
            modifier
                .widthIn(max = LOCKED_SIGN_WIDTH)
                .signboard()
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = Spacing.Md, vertical = Spacing.Sm),
    ) {
        Text(
            text = more,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.signText,
            textAlign = TextAlign.Center,
        )
        Text(
            text = needs,
            style = MaterialTheme.typography.labelMedium,
            color = colors.signTextSoft,
            textAlign = TextAlign.Center,
        )
    }
}

private val LOCKED_SIGN_WIDTH = 360.dp
