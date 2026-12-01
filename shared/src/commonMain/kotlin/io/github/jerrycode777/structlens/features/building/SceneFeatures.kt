package io.github.jerrycode777.structlens.features.building

/*
 * What the owner declared, or what was observed, drawn as features of the sketch: the ground beside the
 * building, a neighbour, an opening and a load on top. Each fades or grows in with its motion value.
 */

internal fun SceneSketch.slope() {
    val slope = motion.shown(SceneFeature.SLOPE_OR_FILL)
    if (slope > 0f) {
        val low = geometry.left(0f).movedBy(-SITE_REACH, SLOPE_DROP)
        val high = geometry.right(0f).movedBy(SITE_REACH, -SLOPE_RISE)
        val knee = geometry.front(0f).movedBy(0f, IsoBuildingGeometry.FOUNDATION_DEPTH + SLOPE_CLEARANCE)
        declaredLine(pathOf(low, knee, high), slope)
        // Ticks under the line say "ground", so the slope does not read as one more wall.
        for (step in 1..SLOPE_TICKS) {
            val along = step / (SLOPE_TICKS + 1f)
            val from = IsoPoint(low.x + (knee.x - low.x) * along, low.y + (knee.y - low.y) * along)
            declaredLine(pathOf(from, from.movedBy(-TICK, TICK)), slope)
        }
    }
}

internal fun SceneSketch.excavation() {
    val excavation = motion.shown(SceneFeature.EXCAVATION_BESIDE)
    if (excavation > 0f) {
        val corner = geometry.right(0f)
        val depth = PIT_DEPTH * excavation
        val pit =
            pathOf(
                corner.movedBy(PIT_GAP, -PIT_GAP * ISO_RISE),
                corner.movedBy(PIT_GAP + 3f, depth),
                corner.movedBy(PIT_GAP + PIT_WIDTH - 3f, depth - PIT_WIDTH * ISO_RISE),
                corner.movedBy(PIT_GAP + PIT_WIDTH, -(PIT_GAP + PIT_WIDTH) * ISO_RISE),
            )
        scope.drawPath(pit, colors.muted.copy(alpha = HATCH_ALPHA * excavation))
        declaredLine(pit, excavation)
    }
}

internal fun SceneSketch.neighbour() {
    val shown = motion.shown(SceneFeature.NEIGHBOUR_CLOSE_BY)
    if (shown <= 0f) return
    val state = scene.stateOf(BuildingPart.NEIGHBOUR)
    val base = geometry.right(0f).movedBy(NEIGHBOUR_GAP, -NEIGHBOUR_GAP * ISO_RISE)
    val far = base.movedBy(NEIGHBOUR_WIDTH, -NEIGHBOUR_WIDTH * ISO_RISE)
    val rise = motion.height * IsoBuildingGeometry.STOREY_HEIGHT * NEIGHBOUR_HEIGHT_RATIO * shown
    val face = pathOf(base, far, far.movedBy(0f, -rise), base.movedBy(0f, -rise), closed = true)
    scope.drawPath(face, colors.ground)
    scope.drawPath(face, colors.rightFace.copy(alpha = shown))
    partLine(
        face,
        if (state ==
            PartState.NOT_APPLICABLE
        ) {
            PartState.NOT_PHOTOGRAPHED
        } else {
            state
        },
        solidOf(BuildingPart.NEIGHBOUR),
        LINE,
    )
}

internal fun SceneSketch.opening() {
    val shown = motion.shown(SceneFeature.OPENING_WHERE_SUPPORT_WAS_REMOVED)
    if (shown <= 0f || motion.height < 1f) return
    // It widens from its middle, the way an opening is cut.
    val middle = (OPENING_FROM + OPENING_TO) / 2f
    val half = (OPENING_TO - OPENING_FROM) / 2f * shown
    val gap =
        pathOf(
            geometry.onLeftFace(middle - half, 0f),
            geometry.onLeftFace(middle - half, OPENING_HEIGHT),
            geometry.onLeftFace(middle + half, OPENING_HEIGHT),
            geometry.onLeftFace(middle + half, 0f),
        )
    scope.drawPath(gap, colors.ground)
    scope.drawPath(gap, colors.muted.copy(alpha = HATCH_ALPHA * shown))
    declaredLine(gap, shown)
}

internal fun SceneSketch.addedLoad() {
    val shown = motion.shown(SceneFeature.ADDED_LOAD_ON_TOP)
    if (shown <= 0f) return
    // It comes down onto the roof.
    val lift = (1f - shown) * LOAD_DROP
    val roof = geometry.roofCenter()
    val drop = (scene.drawnStoreys - motion.height) * IsoBuildingGeometry.STOREY_HEIGHT
    val center = roof.movedBy(LOAD_OFFSET_X, LOAD_OFFSET_Y + drop - lift)
    val left = center.movedBy(-LOAD_HALF, 0f)
    val right = center.movedBy(LOAD_HALF, 0f)
    val tank =
        pathOf(left, left.movedBy(0f, -LOAD_HEIGHT), right.movedBy(0f, -LOAD_HEIGHT), right, closed = true)
    scope.drawPath(tank, colors.ground.copy(alpha = shown))
    declaredLine(tank, shown)
    declaredLine(pathOf(left.movedBy(0f, -LOAD_HEIGHT / 2f), right.movedBy(0f, -LOAD_HEIGHT / 2f)), shown)
}

private const val LINE = 1.5f
private const val HATCH_ALPHA = 0.25f

/** 30° isometric projection: the faces rise 50 units over 86.6. */
private const val ISO_RISE = 0.577f
private const val SITE_REACH = 24f
private const val SLOPE_DROP = 30f
private const val SLOPE_RISE = 8f
private const val SLOPE_CLEARANCE = 6f
private const val SLOPE_TICKS = 4
private const val TICK = 5f
private const val PIT_GAP = 5f
private const val PIT_WIDTH = 24f
private const val PIT_DEPTH = 20f
private const val NEIGHBOUR_GAP = 3f
private const val NEIGHBOUR_WIDTH = 40f
private const val NEIGHBOUR_HEIGHT_RATIO = 0.9f
private const val OPENING_FROM = 0.68f
private const val OPENING_TO = 0.96f
private const val OPENING_HEIGHT = 0.72f

/** Towards the back corner of the roof, clear of the pins that sit around its centre. */
private const val LOAD_OFFSET_X = -2f
private const val LOAD_OFFSET_Y = -20f
private const val LOAD_HALF = 11f
private const val LOAD_HEIGHT = 15f
private const val LOAD_DROP = 22f
