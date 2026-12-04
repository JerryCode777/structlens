package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial

/*
 * Raises the model from its description: floors cut to the outline, walls with thickness and the
 * openings cut out of them, columns, and whatever stands for the roof. Only the storey the plan
 * shows gets walls; the other storeys repeat the outline as translucent shells, because nothing
 * says what their walls are.
 */

/** Polygons collected for one layer before its tree is built. */
internal class LayerDraft(
    val kind: LayerKind,
    val storey: Int,
    val yBase: Float,
    val yTop: Float,
) {
    val polys = ArrayList<MeshPoly>()
}

/** The mesh of [spec]. Pure and deterministic: the same description always gives the same mesh. */
internal fun buildModelMesh(spec: BuildingModelSpec): ModelMesh {
    val drafts = modelLayers(spec)
    return ModelMesh(
        spec = spec,
        layers = drafts.map { LayerMesh(it.kind, it.storey, it.yBase, it.yTop, buildBsp(it.polys)) },
        floorOutline = floorOutline(spec),
        height = drafts.maxOf { it.yTop },
    )
}

private fun floorOutline(spec: BuildingModelSpec): List<P2> =
    if (spec.wallsKnown) grown(spec.outline, spec.sizes.exteriorHalf + FLOOR_OVERHANG) else spec.outline

/** The layers of [spec] before their trees are built, from the ground up. */
internal fun modelLayers(spec: BuildingModelSpec): List<LayerDraft> {
    val layers = ArrayList<LayerDraft>()
    val floor = floorOutline(spec)
    val known = spec.outlineKnown
    for (storey in 0 until spec.storeys) {
        val top = ModelMesh.BASE_HEIGHT + storey * ModelMesh.STOREY_HEIGHT
        val thickness = if (storey == 0) ModelMesh.BASE_HEIGHT else ModelMesh.SLAB_THICKNESS
        val slab = LayerDraft(LayerKind.FLOOR, storey, top - thickness, top)
        when {
            !known -> {
                slab.prism(floor, slab.yBase, top, Surface.GHOST_SLAB, Surface.GHOST_SLAB, storey)
            }

            storey == 0 -> {
                // What the building stands on is drawn as unknown until the owner says they know the foundation.
                val sides = if (spec.foundationKnown) Surface.BASE else Surface.GHOST_SLAB
                slab.prism(grown(floor, BASE_APRON), slab.yBase, top, Surface.FLOOR, sides, storey)
                if (spec.planStorey == 0) slab.streetDoorSteps(spec)
            }

            else -> {
                slab.prism(floor, slab.yBase, top, Surface.FLOOR, Surface.SLAB, storey)
            }
        }
        layers += slab
        val walls = LayerDraft(LayerKind.WALLS, storey, top, top + ModelMesh.STOREY_HEIGHT - ModelMesh.SLAB_THICKNESS)
        if (storey == spec.planStorey && spec.wallsKnown) {
            walls.planWalls(spec, storey, spec.walls, withStairs = true)
        } else if (spec.otherStoreysRepeat) {
            // The owner said this storey has the same walls. What an outside door or a wide opening
            // is up here nobody said, so each is left as an opening that is not identified.
            walls.planWalls(spec, storey, spec.walls.map { it.onAnotherStorey() }, withStairs = false)
        } else {
            walls.shell(spec.outline, storey)
        }
        layers += walls
    }
    val last = spec.storeys - 1
    val lidTop = ModelMesh.BASE_HEIGHT + spec.storeys * ModelMesh.STOREY_HEIGHT
    val lid = LayerDraft(LayerKind.FLOOR, last, lidTop - ModelMesh.SLAB_THICKNESS, lidTop)
    var rim: LayerDraft? = null
    val sloped = spec.roof == RoofKind.GABLE && known && !spec.slopedRoofNotDrawn
    val gable = sloped && spec.outline.size == GABLE_CORNERS
    when {
        // A lid, not a roof: nobody said what the roof is, or it slopes in a way that is not drawn.
        spec.roof == RoofKind.UNDECLARED || !known || spec.slopedRoofNotDrawn -> {
            lid.prism(floor, lid.yBase, lidTop, Surface.GHOST_ROOF, Surface.GHOST_ROOF, last)
        }

        sloped -> {
            lid.prism(floor, lid.yBase, lidTop, Surface.SLAB, Surface.SLAB, last)
        }

        else -> {
            val edge = grown(floor, FLAT_ROOF_EAVE)
            lid.prism(edge, lid.yBase, lidTop, Surface.ROOF, Surface.ROOF, last)
            parapet(edge, lidTop, last)?.let { rim = it }
        }
    }
    layers += lid
    rim?.let { layers += it }
    if (gable) {
        layers += gableRoof(grown(spec.outline, GABLE_EAVE), lidTop, last)
    } else if (sloped) {
        layers += shedRoof(spec.outline, grown(spec.outline, GABLE_EAVE), lidTop, last)
    }
    return layers
}

/** A prism on [outline] from [y0] to [y1]: its top, its underside and a side for each edge of the outline. */
private fun LayerDraft.prism(
    outline: List<P2>,
    y0: Float,
    y1: Float,
    top: Surface,
    rest: Surface,
    storey: Int,
) {
    val count = outline.size
    for (piece in convexPieces(outline)) {
        var bits = 0
        piece.forEachIndexed { index, corner ->
            // An edge between two pieces is a cut of the builder, not an edge of the floor.
            if (piece[(index + 1) % piece.size] == (corner + 1) % count) bits = bits or (1 shl index)
        }
        val corners = piece.map { outline[it] }
        polys += horizontal(corners, y1, up = true, bits, top, storey)
        polys += horizontal(corners, y0, up = false, bits, rest, storey)
    }
    for (index in 0 until count) {
        polys += vertical(outline[index], outline[(index + 1) % count], y0, y1, ALL_EDGES, rest, storey)
    }
}

/** The outline as walls without thickness: what a storey is drawn as when nothing says what its walls are. */
private fun LayerDraft.shell(
    outline: List<P2>,
    storey: Int,
) {
    for (index in outline.indices) {
        val p = outline[index]
        val q = outline[(index + 1) % outline.size]
        polys += vertical(p, q, yBase, yTop, ALL_EDGES, Surface.GHOST_WALL, storey)
    }
}

/** This wall as it is repeated on a storey the plan does not show: its outside doors and wide openings become unidentified ones. */
private fun WallLine.onAnotherStorey(): WallLine =
    if (!exterior) {
        this
    } else {
        copy(
            openings =
                openings.map { gap ->
                    if (gap.style == OpeningStyle.DOOR ||
                        gap.style == OpeningStyle.WIDE
                    ) {
                        gap.copy(style = OpeningStyle.UNKNOWN)
                    } else {
                        gap
                    }
                },
        )
    }

/** [lines], the walls of a storey with their openings, and the plan's columns; its stairs too [withStairs]. */
private fun LayerDraft.planWalls(
    spec: BuildingModelSpec,
    storey: Int,
    lines: List<WallLine>,
    withStairs: Boolean,
) {
    // Ends are the same place within the tolerance a plan is read with, whatever size the plan is drawn at.
    val width = spec.outline.maxOf { it.x } - spec.outline.minOf { it.x }
    val depth = spec.outline.maxOf { it.z } - spec.outline.minOf { it.z }
    val snap = (maxOf(width, depth) * SNAP_SHARE).coerceIn(MIN_SNAP, MAX_SNAP)
    val pieces = wallPieces(lines, spec.sizes.exteriorHalf, spec.sizes.interiorHalf, snap)
    val bands = WallBands(yBase, yTop)
    val course = courseOf(spec.material)
    for (piece in pieces) wall(piece, bands, storey, course, spec.outline)
    for (column in spec.columns) {
        val halfWidth = spec.sizes.columnWidth / 2
        val halfDepth = spec.sizes.columnDepth / 2
        val square =
            listOf(
                P2(column.x - halfWidth, column.z - halfDepth),
                P2(column.x + halfWidth, column.z - halfDepth),
                P2(column.x + halfWidth, column.z + halfDepth),
                P2(column.x - halfWidth, column.z + halfDepth),
            )
        polys += horizontal(square, yTop, up = true, ALL_EDGES, Surface.COLUMN, storey)
        for (index in square.indices) {
            val p = square[index]
            val q = square[(index + 1) % square.size]
            val sides = SIDE_START or SIDE_END
            polys += vertical(p, q, bands.bottom(0), bands.top(0), sides, Surface.COLUMN, storey, bands.shade(0))
            polys += vertical(p, q, bands.bottom(1), bands.top(1), sides, Surface.COLUMN, storey, bands.shade(1))
            polys += vertical(p, q, bands.top(1), yTop, sides or EDGE_TOP, Surface.COLUMN, storey)
        }
    }
    for (beam in spec.beams) beam(beam, spec.sizes, lines, snap, storey)
    if (withStairs) for (flight in spec.stairs) stairs(flight, storey)
}

/**
 * A beam under the floor above: a box hanging from the top of the storey along its run. Where it
 * runs along a wall it is the wall's own top course, so it is drawn just proud of the wall's faces
 * and only its sides and ends are raised: the wall closes it above and below.
 */
private fun LayerDraft.beam(
    beam: BeamLine,
    sizes: ModelSizes,
    lines: List<WallLine>,
    snap: Float,
    storey: Int,
) {
    val run = beam.b - beam.a
    val length = run.length
    if (length <= 0f) return
    val along = run * (1f / length)
    val under = lines.firstOrNull { it.runsUnder(beam, snap) }
    val wallHalf = under?.let { if (it.exterior) sizes.exteriorHalf else sizes.interiorHalf }
    val half = maxOf(sizes.beamWidth / 2, wallHalf?.plus(BEAM_PROUD) ?: 0f)
    val across = P2(-along.z, along.x) * half
    val box = positive(listOf(beam.a - across, beam.b - across, beam.b + across, beam.a + across))
    val bottom = yTop - sizes.beamDepth
    if (under == null) {
        polys += horizontal(box, yTop, up = true, ALL_EDGES, Surface.COLUMN, storey)
        polys += horizontal(box, bottom, up = false, ALL_EDGES, Surface.COLUMN, storey)
    }
    for (index in box.indices) {
        polys += vertical(box[index], box[(index + 1) % box.size], bottom, yTop, ALL_EDGES, Surface.COLUMN, storey)
    }
}

/** True when both ends of [beam] lie on this wall, within [snap]: the beam runs along its top. */
private fun WallLine.runsUnder(
    beam: BeamLine,
    snap: Float,
): Boolean {
    val along = b - a
    val square = along.length * along.length
    if (square <= 0f) return false

    fun away(point: P2): Float {
        val t = (((point.x - a.x) * along.x + (point.z - a.z) * along.z) / square).coerceIn(0f, 1f)
        return (point - (a + along * t)).length
    }
    return away(beam.a) <= snap && away(beam.b) <= snap
}

/**
 * A straight flight from the floor of this storey up to its ceiling: [STAIR_STEPS] solid steps along
 * the run, each one a box from the floor. A schematic of "stairs are here", not their real shape.
 */
private fun LayerDraft.stairs(
    flight: StairFlight,
    storey: Int,
) {
    val run = flight.head - flight.foot
    val length = run.length
    if (length <= 0f) return
    val along = run * (1f / length)
    val across = P2(-along.z, along.x) * (STAIR_WIDTH / 2)
    for (step in 0 until STAIR_STEPS) {
        val from = flight.foot + along * (length * step / STAIR_STEPS)
        val to = flight.foot + along * (length * (step + 1) / STAIR_STEPS)
        val tread = yBase + (yTop - yBase) * (step + 1) / STAIR_STEPS
        val box = positive(listOf(from - across, to - across, to + across, from + across))
        polys += horizontal(box, tread, up = true, ALL_EDGES, Surface.SLAB, storey)
        for (index in box.indices) {
            polys += vertical(box[index], box[(index + 1) % box.size], yBase, tread, ALL_EDGES, Surface.SLAB, storey)
        }
    }
}

/** How the declared material is drawn on an outside wall: as courses, as boards, or plain. */
private enum class Course(
    val spacing: Float,
    val upright: Boolean,
) {
    NONE(0f, false),
    BRICK(0.35f, false),
    ADOBE(0.52f, false),
    BOARDS(0.42f, true),
    SHEET(0.9f, true),
}

private fun courseOf(material: ConstructionMaterial): Course =
    when (material) {
        ConstructionMaterial.CONFINED_MASONRY, ConstructionMaterial.UNREINFORCED_MASONRY -> Course.BRICK
        ConstructionMaterial.ADOBE -> Course.ADOBE
        ConstructionMaterial.TIMBER -> Course.BOARDS
        ConstructionMaterial.STEEL -> Course.SHEET
        ConstructionMaterial.REINFORCED_CONCRETE, ConstructionMaterial.UNKNOWN -> Course.NONE
    }

/** The heights a wall is cut at: two shaded bands at the floor, the sill and the top of the openings. */
internal class WallBands(
    val y0: Float,
    val y1: Float,
) {
    val sill = y0 + ModelMesh.SILL
    val lintel = y0 + ModelMesh.LINTEL
    private val cuts = floatArrayOf(y0, y0 + AO_FIRST, y0 + AO_SECOND, sill, lintel, y1)
    val count: Int get() = cuts.size - 1

    fun bottom(band: Int) = cuts[band]

    fun top(band: Int) = cuts[band + 1]

    /** Darkening near the floor, which is what makes a wall read as standing on it. */
    fun shade(band: Int): Float =
        when (band) {
            0 -> AO_FIRST_SHADE
            1 -> AO_SECOND_SHADE
            else -> 1f
        }

    /** True when a section with [opening] is wall at [band]: under a window's sill and above every opening. */
    fun solid(
        opening: OpeningStyle?,
        band: Int,
    ): Boolean =
        when (opening) {
            null -> true
            OpeningStyle.WINDOW -> top(band) <= sill + HEIGHT_SLACK || bottom(band) >= lintel - HEIGHT_SLACK
            else -> bottom(band) >= lintel - HEIGHT_SLACK
        }

    private companion object {
        const val AO_FIRST = 0.14f
        const val AO_SECOND = 0.42f
        const val AO_FIRST_SHADE = 0.8f
        const val AO_SECOND_SHADE = 0.92f
        const val HEIGHT_SLACK = 1e-4f
    }
}

/** A step on the ground in front of every door of an outside wall of the plan, beyond the edge of the pad. */
private fun LayerDraft.streetDoorSteps(spec: BuildingModelSpec) {
    val reach = spec.sizes.exteriorHalf + FLOOR_OVERHANG + BASE_APRON
    for (wall in spec.walls) {
        if (!wall.exterior) continue
        val outwards = outwardsOf(wall.a, wall.b, spec.outline) ?: continue
        val along = (wall.b - wall.a).normalized()
        for (gap in wall.openings) {
            if (gap.style != OpeningStyle.DOOR) continue
            doorStep(wall.a + along * gap.from, wall.a + along * gap.to, outwards, reach, storey)
        }
    }
}

private fun LayerDraft.wall(
    piece: WallPiece,
    bands: WallBands,
    storey: Int,
    course: Course,
    outline: List<P2>,
) {
    val surface = if (piece.exterior) Surface.WALL else Surface.PARTITION
    val sections = piece.sections
    sections.forEachIndexed { at, section ->
        val previous = sections.getOrNull(at - 1)
        val next = sections.getOrNull(at + 1)
        var sides = 0
        for (edge in section.edges.indices) {
            val kind = section.edges[edge]
            if (kind != EdgeKind.SIDE && kind != EdgeKind.CAP) continue
            // The first long side runs away from the previous section, the second one back towards it.
            val first = kind == EdgeKind.SIDE && sides++ == 0
            val atStart = if (first) previous else next
            val atEnd = if (first) next else previous
            val lined = course.takeIf { piece.exterior && kind == EdgeKind.SIDE }
            face(section, edge, atStart, atEnd, bands, surface, storey, lined)
        }
        if (next != null) jambs(section, next, bands, surface, storey)
        if (section.opening != null) {
            polys += horizontal(section.footprint, bands.lintel, up = false, ALL_EDGES, surface, storey)
            if (section.opening == OpeningStyle.WINDOW) {
                polys += horizontal(section.footprint, bands.sill, up = true, ALL_EDGES, surface, storey)
            }
            infill(section, bands, storey)
            detail(section, piece, bands, storey, outline)
        }
    }
    var bits = 0
    piece.edges.forEachIndexed { index, kind -> if (kind != EdgeKind.JOIN) bits = bits or (1 shl index) }
    polys += horizontal(piece.footprint, bands.y1, up = true, bits, surface, storey)
}

/**
 * The faces raised from one [edge] of [section]: one for each run of heights where the section is
 * wall and the face looks the same. [atStart] and [atEnd] are the sections beside the edge's ends,
 * which decide whether a line is drawn there: only beside an opening.
 */
private fun LayerDraft.face(
    section: WallSection,
    edge: Int,
    atStart: WallSection?,
    atEnd: WallSection?,
    bands: WallBands,
    surface: Surface,
    storey: Int,
    course: Course?,
) {
    val p = section.footprint[edge]
    val q = section.footprint[(edge + 1) % section.footprint.size]

    fun solid(band: Int) = band in 0 until bands.count && bands.solid(section.opening, band)

    fun startLine(band: Int) = section.creaseAtStart[edge] ?: !bands.solid(atStart?.opening, band)

    fun endLine(band: Int) = section.creaseAtEnd[edge] ?: !bands.solid(atEnd?.opening, band)
    var from = 0
    while (from < bands.count) {
        if (!solid(from)) {
            from++
            continue
        }
        var to = from
        while (solid(to + 1) && bands.shade(to + 1) == bands.shade(from) &&
            startLine(to + 1) == startLine(from) && endLine(to + 1) == endLine(from)
        ) {
            to++
        }
        var bits = 0
        if (from > 0 && !solid(from - 1)) bits = bits or EDGE_BOTTOM
        if (!solid(to + 1)) bits = bits or EDGE_TOP
        if (startLine(from)) bits = bits or SIDE_START
        if (endLine(from)) bits = bits or SIDE_END
        val y0 = bands.bottom(from)
        val y1 = bands.top(to)
        val lines = course?.let { courses(p, q, y0, y1, bands.y0, it) }
        polys += vertical(p, q, y0, y1, bits, surface, storey, bands.shade(from), lines)
        from = to + 1
    }
}

/** The sides of an opening: the faces between two sections where only one of them is wall. */
private fun LayerDraft.jambs(
    section: WallSection,
    next: WallSection,
    bands: WallBands,
    surface: Surface,
    storey: Int,
) {
    val cut = section.edges.indexOf(EdgeKind.CUT)
    if (cut < 0) return
    val p = section.footprint[cut]
    val q = section.footprint[(cut + 1) % section.footprint.size]

    // 1 when only this section is wall at the band, 2 when only the next one is, 0 when both or neither.
    fun open(band: Int): Int {
        if (band !in 0 until bands.count) return 0
        val here = bands.solid(section.opening, band)
        val there = bands.solid(next.opening, band)
        return if (here == there) {
            0
        } else if (here) {
            1
        } else {
            2
        }
    }
    var from = 0
    while (from < bands.count) {
        val state = open(from)
        if (state == 0) {
            from++
            continue
        }
        var to = from
        while (open(to + 1) == state) to++
        val bits = if (from == 0) ALL_EDGES and EDGE_BOTTOM.inv() else ALL_EDGES
        val y0 = bands.bottom(from)
        val y1 = bands.top(to)
        // Seen from the side that is open: out of this section, or out of the next one.
        polys +=
            if (state ==
                1
            ) {
                vertical(p, q, y0, y1, bits, surface, storey)
            } else {
                vertical(q, p, y0, y1, bits, surface, storey)
            }
        from = to + 1
    }
}

/** What is built round an opening: a frame in a window or a door, a sill under an outside window, a lintel over a wide opening. */
private fun LayerDraft.detail(
    section: WallSection,
    piece: WallPiece,
    bands: WallBands,
    storey: Int,
    outline: List<P2>,
) {
    val a = section.from
    val b = section.to
    when (section.opening) {
        OpeningStyle.WINDOW -> {
            frame(a, b, bands.sill, bands.lintel, withBottom = true, storey)
            if (piece.exterior) {
                outwardsOf(a, b, outline)?.let { sill(a, b, it, piece.half, bands.sill, storey) }
            }
        }

        OpeningStyle.DOOR -> {
            frame(a, b, bands.y0, bands.lintel, withBottom = false, storey)
        }

        OpeningStyle.WIDE -> {
            lintel(a, b, piece.half, bands.lintel, storey)
        }

        OpeningStyle.UNKNOWN, null -> {}
    }
}

/** What stands in an opening: the glass of a window, the leaf of a door, or a mark for an opening nobody named. */
private fun LayerDraft.infill(
    section: WallSection,
    bands: WallBands,
    storey: Int,
) {
    val a = section.from
    val b = section.to
    when (section.opening) {
        OpeningStyle.WINDOW -> {
            // The glass sits inside the frame, in panes with a bar between them.
            val along = (b - a).normalized()
            val from = a + along * FRAME_BAR
            val to = b - along * FRAME_BAR
            val panes = maxOf(1, ((b - a).length / PANE_WIDTH + 0.5f).toInt())
            val low = bands.sill + FRAME_BAR
            val high = bands.lintel - FRAME_BAR
            for (pane in 0 until panes) {
                val p = from + (to - from) * (pane / panes.toFloat())
                val q = from + (to - from) * ((pane + 1) / panes.toFloat())
                polys += vertical(p, q, low, high, ALL_EDGES, Surface.GLASS, storey)
                if (pane > 0) mullion(p, along, low, high, storey)
            }
        }

        OpeningStyle.DOOR -> {
            // The leaf sits inside the frame.
            val along = (b - a).normalized()
            val from = a + along * FRAME_BAR
            val to = b - along * FRAME_BAR
            val high = bands.lintel - FRAME_BAR
            polys += vertical(from, to, bands.y0, high, ALL_EDGES and EDGE_BOTTOM.inv(), Surface.DOOR, storey)
        }

        OpeningStyle.UNKNOWN -> {
            polys += vertical(a, b, bands.y0, bands.lintel, ALL_EDGES, Surface.UNKNOWN_OPENING, storey)
        }

        // A wide opening holds nothing, and solid wall has no opening.
        OpeningStyle.WIDE, null -> {}
    }
}

/** The lines of the material on the face from [p] to [q] between [y0] and [y1], or null when it has none. */
private fun courses(
    p: P2,
    q: P2,
    y0: Float,
    y1: Float,
    floor: Float,
    course: Course,
): FloatArray? {
    if (course == Course.NONE) return null
    val lines = FloatList()
    if (course.upright) {
        val length = (q - p).length
        var along = course.spacing
        while (along < length - COURSE_MARGIN) {
            val at = p + (q - p) * (along / length)
            lines.add(at.x, y0, at.z)
            lines.add(at.x, y1, at.z)
            along += course.spacing
        }
    } else {
        var y = floor + course.spacing
        while (y < y1 - COURSE_MARGIN) {
            if (y > y0 + COURSE_MARGIN) {
                lines.add(p.x, y, p.z)
                lines.add(q.x, y, q.z)
            }
            y += course.spacing
        }
    }
    return lines.toArrayOrNull()
}

/** Two slopes over a four-cornered [eaves] outline, meeting at a ridge along its longer side, with the two gable ends. */
private fun gableRoof(
    eaves: List<P2>,
    base: Float,
    storey: Int,
): LayerDraft {
    val first = (eaves[1] - eaves[0]).length
    val second = (eaves[2] - eaves[1]).length
    // Turned so that the edges 0→1 and 2→3 are the long ones, under the two slopes.
    val c = if (first >= second) eaves else listOf(eaves[1], eaves[2], eaves[3], eaves[0])
    val top = base + minOf(first, second) * GABLE_RISE
    val layer = LayerDraft(LayerKind.ROOF, storey, base, top)
    val start = (c[0] + c[3]) * 0.5f
    val end = (c[1] + c[2]) * 0.5f

    fun face(vararg corners: Float) = MeshPoly(corners, ALL_EDGES, Surface.ROOF, storey)
    layer.polys += face(c[1].x, base, c[1].z, c[0].x, base, c[0].z, start.x, top, start.z, end.x, top, end.z)
    layer.polys += face(c[3].x, base, c[3].z, c[2].x, base, c[2].z, end.x, top, end.z, start.x, top, start.z)
    layer.polys += face(c[2].x, base, c[2].z, c[1].x, base, c[1].z, end.x, top, end.z)
    layer.polys += face(c[0].x, base, c[0].z, c[3].x, base, c[3].z, start.x, top, start.z)
    // Closed from below, so that the roof is a solid and not two sheets.
    layer.polys += horizontal(c, base, up = false, ALL_EDGES, Surface.ROOF, storey)
    return layer
}

/**
 * One slope over a building with the outline [walls], of any shape: a roof of some thickness that
 * reaches out to [eaves] all round, highest along the back of the outline's shorter direction and
 * lowest at the other side, where its underside meets the slab at [base]. Its edge is a fascia, and
 * the walls go on up to its underside, so it reads as a roof resting on the building and not as a
 * block. A plane fits over any outline, so this never fails for a shape.
 */
private fun shedRoof(
    walls: List<P2>,
    eaves: List<P2>,
    base: Float,
    storey: Int,
): LayerDraft {
    val minX = eaves.minOf { it.x }
    val minZ = eaves.minOf { it.z }
    val width = eaves.maxOf { it.x } - minX
    val depth = eaves.maxOf { it.z } - minZ
    // Across the shorter direction, as a builder would span it; the high side is the back, or the left.
    val acrossDepth = depth <= width
    val rise = minOf(width, depth) * SHED_RISE

    fun under(point: P2): Float {
        val share = if (acrossDepth) (point.z - minZ) / depth else (point.x - minX) / width
        return base + rise * (1f - share.coerceIn(0f, 1f))
    }

    fun over(point: P2): Float = under(point) + ROOF_THICK
    val layer = LayerDraft(LayerKind.ROOF, storey, base, base + rise + ROOF_THICK)
    val count = eaves.size
    for (piece in convexPieces(eaves)) {
        var bits = 0
        piece.forEachIndexed { index, corner ->
            // An edge between two pieces is a cut of the builder, not an edge of the roof.
            if (piece[(index + 1) % piece.size] == (corner + 1) % count) bits = bits or (1 shl index)
        }
        val corners = piece.map { eaves[it] }
        layer.polys += slope(corners, ::over, up = true, bits, storey)
        layer.polys += slope(corners, ::under, up = false, bits, storey)
    }
    // The fascia: the edge of the roof all round, as thick as the roof.
    for (index in 0 until count) {
        val p = eaves[index]
        val q = eaves[(index + 1) % count]
        layer.polys +=
            MeshPoly(
                floatArrayOf(q.x, under(q), q.z, p.x, under(p), p.z, p.x, over(p), p.z, q.x, over(q), q.z),
                ALL_EDGES,
                Surface.ROOF,
                storey,
            )
    }
    // The walls go on up from the slab to the underside of the roof.
    for (index in walls.indices) {
        val p = walls[index]
        val q = walls[(index + 1) % walls.size]
        val atP = under(p)
        val atQ = under(q)
        if (atP - base < FLAT_ENOUGH && atQ - base < FLAT_ENOUGH) continue
        val face = ArrayList<Float>(12)
        face += listOf(q.x, base, q.z, p.x, base, p.z)
        if (atP - base >= FLAT_ENOUGH) face += listOf(p.x, atP, p.z)
        if (atQ - base >= FLAT_ENOUGH) face += listOf(q.x, atQ, q.z)
        layer.polys += MeshPoly(face.toFloatArray(), ALL_EDGES and EDGE_BOTTOM.inv(), Surface.WALL, storey)
    }
    return layer
}

/**
 * The face over [outline] at the height [heightOf] gives each corner, looking up or down. Bit i of
 * [edges] is the edge from corner i.
 */
private fun slope(
    outline: List<P2>,
    heightOf: (P2) -> Float,
    up: Boolean,
    edges: Int,
    storey: Int,
): MeshPoly {
    val count = outline.size
    val xyz = FloatArray(count * 3)
    var bits = 0
    for (index in 0 until count) {
        // A positive outline looks down; looking up, it is walked the other way round.
        val source = outline[if (up) count - 1 - index else index]
        xyz[3 * index] = source.x
        xyz[3 * index + 1] = heightOf(source)
        xyz[3 * index + 2] = source.z
        val edge = if (up) (2 * count - 2 - index) % count else index
        if (edges and (1 shl edge) != 0) bits = bits or (1 shl index)
    }
    return MeshPoly(xyz, bits, Surface.ROOF, storey)
}

/** A level face on [outline] at height [y], looking up or down. Bit i of [edges] is the edge from corner i. */
internal fun horizontal(
    outline: List<P2>,
    y: Float,
    up: Boolean,
    edges: Int,
    surface: Surface,
    storey: Int,
): MeshPoly {
    val count = outline.size
    val xyz = FloatArray(count * 3)
    var bits = 0
    for (index in 0 until count) {
        // A positive outline looks down; looking up, it is walked the other way round.
        val source = if (up) count - 1 - index else index
        xyz[3 * index] = outline[source].x
        xyz[3 * index + 1] = y
        xyz[3 * index + 2] = outline[source].z
        val edge = if (up) (2 * count - 2 - index) % count else index
        if (edges and (1 shl edge) != 0) bits = bits or (1 shl index)
    }
    return MeshPoly(xyz, bits, surface, storey)
}

/**
 * The upright face raised from the edge [p]→[q] of a positive outline, from [y0] to [y1], looking
 * out of the outline. [edges] is made of [EDGE_BOTTOM], [SIDE_START] (at p), [EDGE_TOP] and
 * [SIDE_END] (at q).
 */
internal fun vertical(
    p: P2,
    q: P2,
    y0: Float,
    y1: Float,
    edges: Int,
    surface: Surface,
    storey: Int,
    shade: Float = 1f,
    lines: FloatArray? = null,
): MeshPoly =
    MeshPoly(
        floatArrayOf(q.x, y0, q.z, p.x, y0, p.z, p.x, y1, p.z, q.x, y1, q.z),
        edges,
        surface,
        storey,
        shade,
        lines,
    )

internal const val EDGE_BOTTOM = 1
internal const val SIDE_START = 2
internal const val EDGE_TOP = 4
internal const val SIDE_END = 8
internal const val ALL_EDGES = -1

/** How far a floor reaches beyond the outside face of the walls. */
private const val FLOOR_OVERHANG = 0.1f

/** How far the pad under the building reaches beyond its floor. */
private const val BASE_APRON = 0.3f
private const val FLAT_ROOF_EAVE = 0.12f
private const val GABLE_EAVE = 0.45f
private const val GABLE_RISE = 0.36f
private const val GABLE_CORNERS = 4

/** How much one slope rises, as a share of the side it spans. */
private const val SHED_RISE = 0.28f

/** How thick a sloped roof is at its edge. */
private const val ROOF_THICK = 0.16f

/** A height above the slab smaller than this is the slab. */
private const val FLAT_ENOUGH = 1e-3f

/** How far a beam along a wall stands out of the wall's faces, so that it reads as a band and not as the wall. */
private const val BEAM_PROUD = 0.02f
private const val STAIR_STEPS = 7
private const val STAIR_WIDTH = 0.9f

/**
 * True when the owner said the roof slopes and the model cannot draw a slope over the outline: an
 * outline that is not a shape, with fewer than three corners or no size in one direction. The roof
 * is then left as a translucent lid, and never drawn flat, which would contradict what the owner
 * said. Every outline a valid plan can have gets a roof: two slopes over four corners, one slope
 * over anything else.
 */
internal val BuildingModelSpec.slopedRoofNotDrawn: Boolean
    get() {
        if (roof != RoofKind.GABLE || !outlineKnown) return false
        val width = outline.maxOfOrNull { it.x }?.minus(outline.minOf { it.x }) ?: 0f
        val depth = outline.maxOfOrNull { it.z }?.minus(outline.minOf { it.z }) ?: 0f
        return outline.size < MIN_ROOF_CORNERS || width <= FLAT_ENOUGH || depth <= FLAT_ENOUGH
    }
private const val MIN_ROOF_CORNERS = 3
private const val SNAP_SHARE = 0.022f
private const val MIN_SNAP = 0.15f
private const val MAX_SNAP = 0.45f
private const val PANE_WIDTH = 1.1f
private const val COURSE_MARGIN = 0.08f
