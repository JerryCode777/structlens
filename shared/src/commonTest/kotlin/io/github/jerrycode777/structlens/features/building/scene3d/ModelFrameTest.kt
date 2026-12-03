package io.github.jerrycode777.structlens.features.building.scene3d

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.features.building.ModelFixtures
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The camera, the cutting of polygons and the order they are painted in. */
class ModelFrameTest {
    private val width = 1000f
    private val height = 700f

    private fun near(
        expected: Float,
        actual: Float,
        tolerance: Float = 1e-3f,
    ) = assertTrue(abs(expected - actual) < tolerance, "expected $expected but was $actual")

    private fun viewpoint(
        yaw: Float = CameraPose.DEFAULT_YAW,
        pitch: Float = CameraPose.DEFAULT_PITCH,
        distance: Float = 30f,
        targetY: Float = 2f,
    ) = Viewpoint().apply { set(CameraPose(yaw, pitch, distance, targetY = targetY), width, height) }

    private fun meshOf(assessment: BuildingAssessment) = buildModelMesh(modelSpecOf(assessment))

    // Projection

    @Test
    fun whatTheCameraLooksAtLandsInTheMiddleOfThePicture() {
        val view = viewpoint()

        near(width / 2f, view.screenX(0f, 2f, 0f))
        near(height / 2f, view.screenY(0f, 2f, 0f))
        near(30f, view.depth(0f, 2f, 0f))
    }

    @Test
    fun fromTheStreetTheRightOfTheBuildingIsOnTheRightAndUpIsUp() {
        val view = viewpoint(yaw = 0f, pitch = 0f)

        assertTrue(view.screenX(1f, 2f, 0f) > width / 2f)
        assertTrue(view.screenY(0f, 3f, 0f) < height / 2f)
        // The front of the building, towards +z, is nearer than its back.
        assertTrue(view.depth(0f, 2f, 1f) < view.depth(0f, 2f, -1f))
    }

    @Test
    fun whatIsFartherIsDrawnSmaller() {
        val view = viewpoint(yaw = 0f, pitch = 0f)

        val near = view.screenX(1f, 2f, 5f) - width / 2f
        val far = view.screenX(1f, 2f, -5f) - width / 2f

        assertTrue(near > far && far > 0f, "near $near, far $far")
    }

    @Test
    fun aRayThroughAPointOfThePictureLeadsBackToWhatWasProjectedThere() {
        val view = viewpoint()
        val ray = FloatArray(3)

        view.ray(view.screenX(3f, 1f, -2f), view.screenY(3f, 1f, -2f), ray)

        val depth = view.depth(3f, 1f, -2f)
        near(3f, view.eyeX + depth * ray[0], 1e-2f)
        near(1f, view.eyeY + depth * ray[1], 1e-2f)
        near(-2f, view.eyeZ + depth * ray[2], 1e-2f)
    }

    @Test
    fun aPolygonThatReachesBehindTheEyeIsCutInFrontOfIt() {
        val view = viewpoint(yaw = 0f, pitch = 0.5f, distance = 10f, targetY = 0f)
        // A strip of ground from far in front of the eye to far behind it.
        val strip = floatArrayOf(-1f, 0f, -50f, 1f, 0f, -50f, 1f, 0f, 50f, -1f, 0f, 50f)
        val out = FloatArray(2 * 5)

        val count = view.projectClipped(strip, 4, out)

        assertEquals(4, count)
        assertTrue((0 until count).all { out[2 * it].isFinite() && out[2 * it + 1].isFinite() })
        assertEquals(0, view.projectClipped(floatArrayOf(0f, 0f, 40f, 1f, 0f, 40f, 1f, 0f, 50f), 3, out))
    }

    @Test
    fun aTallerModelIsLookedAtFromFartherAway() {
        val low = fitDistance(radius = 6f, height = 3f, pitch = 0.4f, focal = 1000f, width = 400f, freeHeight = 800f)
        val wide = fitDistance(radius = 6f, height = 3f, pitch = 0.4f, focal = 1000f, width = 1200f, freeHeight = 800f)
        val tall = fitDistance(radius = 6f, height = 30f, pitch = 0.4f, focal = 1000f, width = 1200f, freeHeight = 800f)

        // On a narrow picture the width decides, on a wide one the height does.
        assertTrue(low > wide)
        assertTrue(tall > wide)
    }

    // Cutting

    @Test
    fun cuttingAPolygonKeepsItsEdgesAndGivesTheCutNone() {
        // A square in the plane z = 0, every edge drawn, cut down the middle by the plane x = 0.
        val square = MeshPoly(floatArrayOf(-1f, 0f, 0f, 1f, 0f, 0f, 1f, 2f, 0f, -1f, 2f, 0f), ALL_EDGES, Surface.WALL)

        val (front, back) = split(square, 1f, 0f, 0f, 0f)

        for (half in listOf(assertNotNull(front), assertNotNull(back))) {
            assertEquals(4, half.size)
            // Three of the four edges were edges of the square; the fourth is the cut.
            val drawn = (0 until 4).filter { half.edges and (1 shl it) != 0 }
            assertEquals(3, drawn.size)
            val cut = (0 until 4).single { it !in drawn }
            near(0f, half.xyz[3 * cut])
            near(0f, half.xyz[3 * ((cut + 1) % 4)])
            near(square.nz, half.nz)
        }
    }

    @Test
    fun linesDrawnOnAPolygonAreCutWithIt() {
        val course = floatArrayOf(-1f, 1f, 0f, 1f, 1f, 0f)
        val square =
            MeshPoly(
                floatArrayOf(-1f, 0f, 0f, 1f, 0f, 0f, 1f, 2f, 0f, -1f, 2f, 0f),
                ALL_EDGES,
                Surface.WALL,
                lines = course,
            )

        val (front, back) = split(square, 1f, 0f, 0f, 0f)

        val right = assertNotNull(front?.lines)
        val left = assertNotNull(back?.lines)
        assertEquals(listOf(0f, 1f), listOf(right[0], right[3]).sorted())
        assertEquals(listOf(-1f, 0f), listOf(left[0], left[3]).sorted())
    }

    @Test
    fun aPolygonOnOneSideOfThePlaneIsNotCut() {
        val square = MeshPoly(floatArrayOf(1f, 0f, 0f, 2f, 0f, 0f, 2f, 2f, 0f, 1f, 2f, 0f), ALL_EDGES, Surface.WALL)

        val (front, back) = split(square, 1f, 0f, 0f, 0f)

        assertEquals(4, front?.size)
        assertEquals(ALL_EDGES and 0b1111, assertNotNull(front).edges and 0b1111)
        assertNull(back)
    }

    // Painting order

    @Test
    fun ofTwoWallsTheFartherOneIsPaintedFirstFromEitherSide() {
        val front = vertical(P2(-1f, 1f), P2(1f, 1f), 0f, 2f, ALL_EDGES, Surface.GLASS, 0)
        val back = vertical(P2(-1f, -1f), P2(1f, -1f), 0f, 2f, ALL_EDGES, Surface.DOOR, 0)
        val layer = LayerMesh(LayerKind.WALLS, 0, 0f, 2f, buildBsp(listOf(front, back)))
        val order = IntArray(2)

        assertEquals(2, layer.order(0f, 1f, 10f, order))
        assertEquals(listOf(Surface.DOOR, Surface.GLASS), order.map { layer.surface[it] })

        layer.order(0f, 1f, -10f, order)
        assertEquals(listOf(Surface.GLASS, Surface.DOOR), order.map { layer.surface[it] })
    }

    @Test
    fun wallsThatPassThroughEachOtherAreCutSoThatAnOrderExists() {
        val along = vertical(P2(-1f, 0f), P2(1f, 0f), 0f, 2f, ALL_EDGES, Surface.GLASS, 0)
        val across = vertical(P2(0f, -1f), P2(0f, 1f), 0f, 2f, ALL_EDGES, Surface.DOOR, 0)

        val layer = LayerMesh(LayerKind.WALLS, 0, 0f, 2f, buildBsp(listOf(along, across)))

        assertEquals(3, layer.polyCount)
    }

    /**
     * The test of the whole pipeline: for points all over the picture, the polygon painted last
     * there must be the one that is really nearest to the eye. Checked for a home with walls that
     * meet, columns inside walls, openings and several storeys, from low, high and behind, stacked
     * and lifted apart.
     */
    @Test
    fun whatIsPaintedLastIsWhatIsNearest() {
        for (assessment in listOf(ModelFixtures.familyHome, ModelFixtures.overAShop, ModelFixtures.adobeHouse)) {
            val mesh = meshOf(assessment)
            val frame = ModelFrame(mesh)
            for (explode in listOf(0f, 1f)) {
                for ((yaw, pitch) in listOf(0.66f to 0.42f, 2.4f to 0.08f, -1.9f to 1.2f, 3.6f to 0.25f, 0f to 0.02f)) {
                    frame.place(build = 1f, explode = explode, visibleLevels = mesh.levels.toFloat())
                    val top = mesh.shownTop(explode, mesh.levels.toFloat())
                    val view = viewpoint(yaw, pitch, distance = 34f + top, targetY = top / 2f)
                    frame.update(view)
                    assertTrue(frame.count > 0)
                    checkNearestIsLast(frame, view, "${assessment.id} exploded $explode from yaw $yaw pitch $pitch")
                }
            }
        }
    }

    /**
     * The same check for what the plan and the owner's answers add: a flight of stairs among the
     * walls, one slope over an outline with a part sticking out, one over a notched outline and two
     * slopes over a rectangle.
     */
    @Test
    fun stairsAndSlopedRoofsOverAnyOutlineArePaintedInOrder() {
        val cases =
            listOf("demo-unverified-expansion", "demo-adobe-heavy-roof", "demo-grown-in-stages", "demo-removed-wall")
                .map { id -> DemoAssessments.all.first { it.id == id } }
                .map { it.copy(profile = it.profile.copy(roofShape = RoofShape.SLOPED)) }
        for (assessment in cases) {
            val mesh = meshOf(assessment)
            assertTrue(mesh.layers.any { it.kind == LayerKind.ROOF }, assessment.id)
            val frame = ModelFrame(mesh)
            for (explode in listOf(0f, 1f)) {
                for ((yaw, pitch) in listOf(0.66f to 0.42f, 2.4f to 0.08f, -1.9f to 1.2f, 3.6f to 0.25f)) {
                    frame.place(build = 1f, explode = explode, visibleLevels = mesh.levels.toFloat())
                    val top = mesh.shownTop(explode, mesh.levels.toFloat())
                    val view = viewpoint(yaw, pitch, distance = 34f + top, targetY = top / 2f)
                    frame.update(view)
                    checkNearestIsLast(frame, view, "${assessment.id} exploded $explode from yaw $yaw pitch $pitch")
                }
            }
        }
    }

    /**
     * A drawing nobody would make, to see that nothing depends on walls being tidy: many walls at
     * any angle, crossing and ending anywhere, with openings wherever they fall. The mesh is still
     * built, while it is still being built up it is still painted in order, and so is it from every side.
     */
    @Test
    fun wallsAtAnyAngleThatCrossAnywhereAreStillPaintedInOrder() {
        var seed = 20261207L

        fun random(): Float {
            seed = (seed * 6364136223846793005L + 1442695040888963407L) and Long.MAX_VALUE
            return (seed ushr 40).toFloat() / 8388608f
        }
        val outline = listOf(P2(-5f, -5f), P2(5f, -5f), P2(5f, 5f), P2(-5f, 5f))
        val ring = outline.indices.map { WallLine(outline[it], outline[(it + 1) % 4], true) }
        val inside =
            List(40) {
                val a = P2(random() * 9f - 4.5f, random() * 9f - 4.5f)
                val b = P2(random() * 9f - 4.5f, random() * 9f - 4.5f)
                val from = random() * (b - a).length
                WallLine(a, b, exterior = false, listOf(WallGap(from, from + 1f, OpeningStyle.entries[it % 4])))
            }
        val spec =
            modelSpecOf(ModelFixtures.overAShop).copy(
                outline = outline,
                walls = ring + inside,
                columns = List(12) { P2(random() * 9f - 4.5f, random() * 9f - 4.5f) },
            )

        val mesh = buildModelMesh(spec)
        val frame = ModelFrame(mesh)

        assertTrue(mesh.polyCount > 500, "only ${mesh.polyCount} polygons")
        for (build in listOf(0.2f, 1f)) {
            for ((yaw, pitch) in listOf(0.66f to 0.42f, 2.9f to 0.1f, -1.2f to 1.3f)) {
                frame.place(build = build, explode = 0f, visibleLevels = mesh.levels.toFloat())
                val view = viewpoint(yaw, pitch, distance = 44f, targetY = 4f)
                frame.update(view)
                checkNearestIsLast(frame, view, "any walls built to $build from yaw $yaw pitch $pitch")
            }
        }
    }

    private fun checkNearestIsLast(
        frame: ModelFrame,
        view: Viewpoint,
        where: String,
    ) {
        val ray = FloatArray(3)
        var checked = 0
        for (row in 1 until ROWS) {
            for (column in 1 until COLUMNS) {
                // Off the round numbers, so a point does not sit exactly on an edge.
                val x = width * column / COLUMNS + 0.37f
                val y = height * row / ROWS + 0.21f
                val painted = frame.pick(x, y)
                if (painted < 0) continue
                view.ray(x, y, ray)
                var nearest = Float.MAX_VALUE
                for (drawn in 0 until frame.count) {
                    if (!contains(frame, drawn, x, y)) continue
                    nearest = minOf(nearest, depthAlong(frame, drawn, view, ray))
                }
                val shown = depthAlong(frame, painted, view, ray)
                assertTrue(
                    shown <= nearest + DEPTH_SLACK,
                    "$where: at ($x, $y) a ${frame.surfaceAt(
                        painted,
                    )} at depth $shown is painted over something at $nearest",
                )
                checked++
            }
        }
        assertTrue(checked > 50, "$where: only $checked points of the picture are on the model")
    }

    private fun contains(
        frame: ModelFrame,
        drawn: Int,
        x: Float,
        y: Float,
    ): Boolean {
        var inside = false
        val first = frame.pointStart[drawn]
        val end = frame.pointStart[drawn + 1]
        var previous = end - 1
        for (corner in first until end) {
            val ax = frame.points[2 * corner]
            val ay = frame.points[2 * corner + 1]
            val bx = frame.points[2 * previous]
            val by = frame.points[2 * previous + 1]
            if ((ay > y) != (by > y) && x < ax + (y - ay) / (by - ay) * (bx - ax)) inside = !inside
            previous = corner
        }
        return inside
    }

    /** How far along [ray] from the eye the plane of a drawn polygon is, as the frame placed it. */
    private fun depthAlong(
        frame: ModelFrame,
        drawn: Int,
        view: Viewpoint,
        ray: FloatArray,
    ): Float {
        val index = frame.drawLayer[drawn]
        val layer = frame.mesh.layers[index]
        val poly = frame.drawPoly[drawn]
        val first = layer.start[poly]
        // Three corners as placed give the plane, whatever was done to the layer.
        val p = FloatArray(9)
        for (corner in 0 until 3) {
            p[3 * corner] = layer.xyz[3 * (first + corner)]
            p[3 * corner + 1] = frame.placed(index, layer.xyz[3 * (first + corner) + 1])
            p[3 * corner + 2] = layer.xyz[3 * (first + corner) + 2]
        }
        val ux = p[3] - p[0]
        val uy = p[4] - p[1]
        val uz = p[5] - p[2]
        val vx = p[6] - p[0]
        val vy = p[7] - p[1]
        val vz = p[8] - p[2]
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val along = nx * ray[0] + ny * ray[1] + nz * ray[2]
        if (abs(along) < 1e-9f) return Float.MAX_VALUE
        return (nx * (p[0] - view.eyeX) + ny * (p[1] - view.eyeY) + nz * (p[2] - view.eyeZ)) / along
    }

    // Layers

    @Test
    fun nothingIsBuiltAtTheStartAndEverythingAtTheEnd() {
        val mesh = meshOf(ModelFixtures.overAShop)
        val frame = ModelFrame(mesh)
        val everything = mesh.levels.toFloat()

        frame.place(build = 0f, explode = 0f, visibleLevels = everything)
        frame.update(viewpoint())
        assertEquals(0, frame.count)

        frame.place(build = 1f, explode = 0f, visibleLevels = everything)
        assertTrue(frame.lift.all { it == 0f } && frame.rise.all { it == 1f } && frame.alpha.all { it == 1f })
        near(mesh.height, frame.top())
    }

    @Test
    fun theBuildingGoesUpFromTheGroundStoreyByStoreyAndTheRoofComesLast() {
        val mesh = meshOf(ModelFixtures.overAShop)
        val frame = ModelFrame(mesh)

        frame.place(build = 0.45f, explode = 0f, visibleLevels = mesh.levels.toFloat())

        // Three storeys and the roof: at 45 % the ground storey stands, the second is going up, the rest is not there.
        assertEquals(1f, frame.rise[1])
        assertTrue(frame.rise[3] > 0f && frame.rise[3] < 1f, "the second storey's walls are at ${frame.rise[3]}")
        assertEquals(0f, frame.rise[5])
        assertEquals(0f, frame.alpha[mesh.layers.lastIndex])
    }

    @Test
    fun aFloorLandsALittlePastItsPlaceAndSettlesExactlyOnIt() {
        assertEquals(0f, landing(0f), 1e-6f)
        assertEquals(1f, landing(1f), 1e-6f)
        val steps = (0..1000).map { landing(it / 1000f) }
        assertTrue(steps.max() > 1f, "it goes past its place")
        assertTrue(steps.max() <= 1f + LANDING_PAST, "but only a little: ${steps.max()}")
        assertTrue(steps.min() >= 0f)

        val mesh = meshOf(ModelFixtures.overAShop)
        val frame = ModelFrame(mesh)
        var lowest = 0f
        for (step in 0..200) {
            frame.place(build = step / 200f, explode = 0f, visibleLevels = mesh.levels.toFloat())
            // Nothing is ever more than opaque, and walls only ever grow up to their height.
            assertTrue(frame.alpha.all { it in 0f..1f })
            assertTrue(frame.rise.all { it in 0f..1f })
            lowest = minOf(lowest, frame.lift.min())
        }
        // A floor dips below its place by a few centimetres at most, and ends exactly on it.
        assertTrue(lowest < 0f && lowest > -0.08f, "the lowest a floor went: $lowest")
        frame.place(build = 1f, explode = 0f, visibleLevels = mesh.levels.toFloat())
        assertTrue(frame.lift.all { it == 0f })
    }

    @Test
    fun liftingTheStoreysApartRaisesEachOneMoreThanTheOneBelow() {
        val mesh = meshOf(ModelFixtures.overAShop)
        val frame = ModelFrame(mesh)

        frame.place(build = 1f, explode = 1f, visibleLevels = mesh.levels.toFloat())

        assertEquals(0f, frame.lift[0])
        // A storey's floor and its walls move together, and each storey clears the one below.
        assertEquals(frame.lift[2], frame.lift[3])
        assertEquals(EXPLODE_GAP, frame.lift[3] - frame.lift[1])
        near(mesh.height + mesh.spec.storeys * EXPLODE_GAP, frame.top())
    }

    @Test
    fun lookingIntoAStoreyTakesAwayEverythingAboveIt() {
        val mesh = meshOf(ModelFixtures.overAShop)
        val frame = ModelFrame(mesh)

        frame.place(build = 1f, explode = 0f, visibleLevels = 2f)
        frame.update(viewpoint())

        // The first two storeys stay; the third and the lid are gone.
        assertEquals(listOf(1f, 1f, 1f, 1f, 0f, 0f, 0f), frame.alpha.toList())
        assertTrue((0 until frame.count).all { frame.drawLayer[it] <= 3 })
        near(mesh.floorHeight(2) - ModelMesh.SLAB_THICKNESS, frame.top())
    }

    @Test
    fun theLayerTheEyeIsLevelWithIsPaintedLast() {
        val mesh = meshOf(ModelFixtures.overAShop)
        val frame = ModelFrame(mesh)
        frame.place(build = 1f, explode = 0f, visibleLevels = mesh.levels.toFloat())

        // An eye level with the walls of the second storey.
        val eyeHeight = mesh.floorHeight(1) + 1f
        frame.update(Viewpoint().apply { set(CameraPose(0.5f, 0f, 30f, targetY = eyeHeight), width, height) })

        val layers = (0 until frame.count).map { frame.drawLayer[it] }.distinct()
        assertEquals(3, layers.last())
        // What is below it goes up from the ground; what is above it comes down from the top.
        assertEquals(listOf(0, 1, 2), layers.take(3))
        assertEquals(layers.drop(3).dropLast(1).sortedDescending(), layers.drop(3).dropLast(1))
    }

    private companion object {
        const val COLUMNS = 46
        const val ROWS = 34
        const val DEPTH_SLACK = 0.03f
    }
}
