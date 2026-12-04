package io.github.jerrycode777.structlens.features.building.scene3d

/*
 * The detail that makes the model read as a building and not as boxes: frames in the openings, a
 * sill under a window, a lintel over a wide opening, a step at a street door, a parapet round a
 * flat roof. Every piece follows from something the plan or the owner already says (an opening and
 * its kind, an outside wall, a flat roof); none of it adds a fact, and none of it is to scale.
 */

/** An upright face from [p] to [q] between [y0] and [y1] that looks towards [towards]. */
private fun facing(
    p: P2,
    q: P2,
    y0: Float,
    y1: Float,
    towards: P2,
    surface: Surface,
    storey: Int,
    edges: Int = ALL_EDGES,
): MeshPoly {
    val face = vertical(p, q, y0, y1, edges, surface, storey)
    return if (face.nx * towards.x + face.nz * towards.z >= 0f) face else vertical(q, p, y0, y1, edges, surface, storey)
}

/** A level face over the four corners [corners] at height [y], looking up or down. */
private fun level(
    corners: List<P2>,
    y: Float,
    up: Boolean,
    surface: Surface,
    storey: Int,
): MeshPoly = horizontal(positive(corners), y, up, ALL_EDGES, surface, storey)

/** A box on the rectangle [corners] from [y0] to [y1]: its top, its sides and, [withUnderside], its underside. */
internal fun LayerDraft.box(
    corners: List<P2>,
    y0: Float,
    y1: Float,
    surface: Surface,
    storey: Int,
    withUnderside: Boolean = false,
) = box(polys, corners, y0, y1, surface, storey, withUnderside)

/**
 * A box on the rectangle [corners] from [y0] to [y1], added to [polys]: its top, its sides and,
 * [withUnderside], its underside. Every face carries [group].
 */
internal fun box(
    polys: MutableList<MeshPoly>,
    corners: List<P2>,
    y0: Float,
    y1: Float,
    surface: Surface,
    storey: Int,
    withUnderside: Boolean = false,
    group: Int = -1,
) {
    val outline = positive(corners)
    polys += horizontal(outline, y1, up = true, ALL_EDGES, surface, storey, group)
    if (withUnderside) polys += horizontal(outline, y0, up = false, ALL_EDGES, surface, storey, group)
    for (index in outline.indices) {
        polys +=
            vertical(
                outline[index],
                outline[(index + 1) % outline.size],
                y0,
                y1,
                ALL_EDGES,
                surface,
                storey,
                group = group,
            )
    }
}

/**
 * The frame of the opening from [a] to [b] on a wall's centre line, between [y0] and [y1]: a bar on
 * each side and one across the top, and one across the bottom [withBottom]. Each bar shows its two
 * faces along the wall and the face that looks into the opening; the side against the wall is never seen.
 */
internal fun LayerDraft.frame(
    a: P2,
    b: P2,
    y0: Float,
    y1: Float,
    withBottom: Boolean,
    storey: Int,
) {
    val length = (b - a).length
    if (length <= 2 * FRAME_BAR + FRAME_SLACK || y1 - y0 <= 2 * FRAME_BAR + FRAME_SLACK) return
    val along = (b - a) * (1f / length)
    val out = P2(-along.z, along.x)
    val depth = out * (FRAME_DEPTH / 2)
    val bar = along * FRAME_BAR
    val low = if (withBottom) y0 + FRAME_BAR else y0
    val high = y1 - FRAME_BAR

    fun upright(
        from: P2,
        to: P2,
        inner: P2,
        into: P2,
    ) {
        polys += facing(from + depth, to + depth, y0, y1, out, Surface.FRAME, storey)
        polys += facing(from - depth, to - depth, y0, y1, out * -1f, Surface.FRAME, storey)
        polys += facing(inner - depth, inner + depth, low, high, into, Surface.FRAME, storey)
    }
    upright(a, a + bar, a + bar, along)
    upright(b - bar, b, b - bar, along * -1f)

    fun across(
        bottom: Float,
        top: Float,
        reveal: Float,
        up: Boolean,
    ) {
        val from = a + bar
        val to = b - bar
        polys += facing(from + depth, to + depth, bottom, top, out, Surface.FRAME, storey)
        polys += facing(from - depth, to - depth, bottom, top, out * -1f, Surface.FRAME, storey)
        polys += level(listOf(from - depth, to - depth, to + depth, from + depth), reveal, up, Surface.FRAME, storey)
    }
    across(high, y1, high, up = false)
    if (withBottom) across(y0, low, low, up = true)
}

/** An upright bar of the frame at [at] on the centre line of a window, between its panes. */
internal fun LayerDraft.mullion(
    at: P2,
    along: P2,
    y0: Float,
    y1: Float,
    storey: Int,
) {
    val out = P2(-along.z, along.x)
    val depth = out * (FRAME_DEPTH / 2)
    val half = along * (MULLION / 2)
    polys += facing(at - half + depth, at + half + depth, y0, y1, out, Surface.FRAME, storey)
    polys += facing(at - half - depth, at + half - depth, y0, y1, out * -1f, Surface.FRAME, storey)
}

/**
 * The sill under a window from [a] to [b] in an outside wall whose outside is towards [outwards]:
 * a slab a little longer than the window that stands out from the wall's face, which is [half] from
 * the centre line.
 */
internal fun LayerDraft.sill(
    a: P2,
    b: P2,
    outwards: P2,
    half: Float,
    top: Float,
    storey: Int,
) {
    val along = (b - a).normalized()
    val from = a - along * SILL_PAST
    val to = b + along * SILL_PAST
    val near = outwards * (half - SILL_INTO)
    val far = outwards * (half + SILL_OUT)
    box(
        listOf(from + near, to + near, to + far, from + far),
        top - SILL_THICK,
        top,
        Surface.SLAB,
        storey,
        withUnderside = true,
    )
}

/**
 * The lintel over a wide opening from [a] to [b]: a beam the width of the wall and a little more,
 * resting a little past each side. It says that something spans the opening, which the opening
 * itself implies; it says nothing about what that is or whether it is enough.
 */
internal fun LayerDraft.lintel(
    a: P2,
    b: P2,
    half: Float,
    under: Float,
    storey: Int,
) {
    val along = (b - a).normalized()
    val out = P2(-along.z, along.x) * (half + LINTEL_PROUD)
    val from = a - along * LINTEL_BEARING
    val to = b + along * LINTEL_BEARING
    box(
        listOf(from - out, to - out, to + out, from + out),
        under - LINTEL_DROP,
        under + LINTEL_DEPTH,
        Surface.SLAB,
        storey,
        withUnderside = true,
    )
}

/** The step in front of a street door from [a] to [b], on the ground beyond the edge of the pad at [reach] from the wall. */
internal fun LayerDraft.doorStep(
    a: P2,
    b: P2,
    outwards: P2,
    reach: Float,
    storey: Int,
) {
    val near = outwards * (reach - STEP_INTO)
    val far = outwards * (reach + STEP_DEPTH)
    box(listOf(a + near, b + near, b + far, a + far), yBase, yBase + (yTop - yBase) * STEP_SHARE, Surface.SLAB, storey)
}

/**
 * A low wall round a flat roof, along [edge], the edge of the roof slab: what a flat roof that is
 * walked on has around it. It is a wall of the building, so it takes the walls' colour.
 */
internal fun parapet(
    edge: List<P2>,
    base: Float,
    storey: Int,
): LayerDraft? {
    val inner = grown(edge, -PARAPET_THICK)
    // An outline that cannot be shrunk evenly, such as one with a very sharp corner, gets no parapet.
    if (inner === edge || inner.size != edge.size) return null
    val layer = LayerDraft(LayerKind.ROOF, storey, base, base + PARAPET_HEIGHT)
    val count = edge.size
    for (index in 0 until count) {
        val next = (index + 1) % count
        layer.polys += vertical(edge[index], edge[next], base, layer.yTop, ALL_EDGES, Surface.WALL, storey)
        layer.polys += vertical(inner[next], inner[index], base, layer.yTop, ALL_EDGES, Surface.WALL, storey)
        val top = listOf(edge[index], edge[next], inner[next], inner[index])
        // Only the two long edges are edges of the parapet; the short ones are where two pieces meet.
        layer.polys += horizontal(top, layer.yTop, up = true, TOP_LONG_EDGES, Surface.WALL, storey)
    }
    return layer
}

/** The side of [a]→[b] that is outside [outline]: a unit vector across the wall, or null when neither side is. */
internal fun outwardsOf(
    a: P2,
    b: P2,
    outline: List<P2>,
): P2? {
    val along = (b - a).normalized()
    val across = P2(-along.z, along.x)
    val middle = (a + b) * 0.5f
    val one = inside(middle + across * OUTSIDE_PROBE, outline)
    val other = inside(middle - across * OUTSIDE_PROBE, outline)
    return when {
        one && !other -> across * -1f
        other && !one -> across
        else -> null
    }
}

/** How wide a bar of a frame is, and how deep the frame is across the wall. */
internal const val FRAME_BAR = 0.07f
private const val FRAME_DEPTH = 0.09f
private const val FRAME_SLACK = 0.05f
private const val MULLION = 0.05f
private const val SILL_PAST = 0.08f
private const val SILL_OUT = 0.11f
private const val SILL_INTO = 0.02f
private const val SILL_THICK = 0.07f
private const val LINTEL_PROUD = 0.03f
private const val LINTEL_BEARING = 0.18f
private const val LINTEL_DROP = 0.03f
private const val LINTEL_DEPTH = 0.2f
private const val STEP_INTO = 0.02f
private const val STEP_DEPTH = 0.36f
private const val STEP_SHARE = 0.5f
private const val PARAPET_THICK = 0.14f
private const val PARAPET_HEIGHT = 0.42f
private const val OUTSIDE_PROBE = 0.6f

/** The first and third edges of a level face made of two long sides and two short ones. */
private const val TOP_LONG_EDGES = 0b0101

/** A level face on [outline] at height [y], looking up or down. Bit i of [edges] is the edge from corner i. */
internal fun horizontal(
    outline: List<P2>,
    y: Float,
    up: Boolean,
    edges: Int,
    surface: Surface,
    storey: Int,
    group: Int = -1,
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
    return MeshPoly(xyz, bits, surface, storey, group = group)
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
    group: Int = -1,
): MeshPoly =
    MeshPoly(
        floatArrayOf(q.x, y0, q.z, p.x, y0, p.z, p.x, y1, p.z, q.x, y1, q.z),
        edges,
        surface,
        storey,
        shade,
        lines,
        group,
    )

internal const val EDGE_BOTTOM = 1
internal const val SIDE_START = 2
internal const val EDGE_TOP = 4
internal const val SIDE_END = 8
internal const val ALL_EDGES = -1
