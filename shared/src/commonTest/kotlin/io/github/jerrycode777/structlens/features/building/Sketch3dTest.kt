package io.github.jerrycode777.structlens.features.building

import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingHistory
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ElementType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The 3D layer of the sketch: projection, which faces are in front, where pins land and what the camera may do. */
class Sketch3dTest {
    private val engine = StructuralRuleEngine()
    private val quarterTurn = (PI / 2).toFloat()

    private fun near(
        expected: Float,
        actual: Float,
        tolerance: Float = 1e-4f,
    ) = assertTrue(abs(expected - actual) < tolerance, "expected $expected but was $actual")

    private fun sceneOf(assessment: BuildingAssessment) = buildingSceneOf(assessment, engine.evaluate(assessment))

    private fun storeys(count: Int) =
        sceneOf(BuildingAssessment(id = "a1", title = "T", profile = BuildingProfile(storeys = count)))

    private fun frame(
        mesh: SceneMesh,
        camera: SketchCamera = SketchCamera(),
        height: Float = mesh.storeys.toFloat(),
        explode: Float = 0f,
    ) = SceneFrame.of(mesh, FramePose(camera, height, explode), width = 800f, height = 700f, pinSpacing = 28f)

    // Projection

    @Test
    fun aLevelCameraFromTheFrontLeavesWidthAndHeightAsTheyAre() {
        val camera = SketchCamera(yaw = 0f, pitch = 0f)

        val view = camera.view(Vec3(2f, 3f, 5f))

        near(2f, view.x)
        near(3f, view.y)
        near(5f, view.depth)
    }

    @Test
    fun turningAQuarterBringsTheRightSideToTheFront() {
        // The yaw that shows the right side head-on turns the building's +x axis towards the viewer.
        val camera = SketchCamera(yaw = -quarterTurn, pitch = 0f)

        val right = camera.view(Vec3.RIGHT)

        near(0f, right.x)
        near(1f, right.depth)
        assertTrue(camera.facing(Vec3.RIGHT) > 0.99f)
        assertTrue(camera.facing(Vec3.LEFT) < -0.99f)
        near(0f, camera.facing(Vec3.FRONT))
    }

    @Test
    fun lookingDownShowsTheTopAndDrawsNearerGroundLowerOnTheScreen() {
        val camera = SketchCamera(yaw = 0f, pitch = 0.5f)

        assertTrue(camera.facing(Vec3.UP) > 0f)
        // Screen y grows upwards in view space: a point nearer the viewer on the ground is lower.
        assertTrue(camera.view(Vec3(0f, 0f, 1f)).y < camera.view(Vec3(0f, 0f, -1f)).y)
        assertTrue(camera.view(Vec3(0f, 0f, 1f)).depth > camera.view(Vec3(0f, 0f, -1f)).depth)
    }

    @Test
    fun projectionKeepsLengths() {
        val camera = SketchCamera(yaw = 0.7f, pitch = 0.4f)
        val a = camera.view(Vec3(1f, 2f, -0.5f))
        val b = camera.view(Vec3(-0.3f, 0.2f, 1.4f))
        val distance = Vec3(a.x - b.x, a.y - b.y, a.depth - b.depth).length

        near((Vec3(1f, 2f, -0.5f) - Vec3(-0.3f, 0.2f, 1.4f)).length, distance)
    }

    @Test
    fun theCameraIsKeptAboveTheGroundAndWithinItsZoom() {
        val wild = SketchCamera(yaw = 40f, pitch = -3f, zoom = 90f).clamped()

        assertEquals(SketchCamera.MIN_PITCH, wild.pitch)
        assertEquals(SketchCamera.MAX_ZOOM, wild.zoom)
        // Yaw is free: the building can be turned all the way round, any number of times.
        assertEquals(40f, wild.yaw)
        assertEquals(SketchCamera.MAX_PITCH, SketchCamera(pitch = 9f).clamped().pitch)
        assertEquals(SketchCamera.MIN_ZOOM, SketchCamera(zoom = 0.01f).clamped().zoom)
    }

    @Test
    fun theCameraTurnsToShowASurfaceByTheShortestWay() {
        for (normal in listOf(Vec3.FRONT, Vec3.RIGHT, Vec3.BACK, Vec3.LEFT)) {
            val yaw = assertNotNull(SketchCamera.yawShowing(normal))
            assertTrue(SketchCamera(yaw = yaw).facing(normal) > 0.8f, normal.toString())
        }
        // A roof is shown from every side, so there is nothing to turn to.
        assertNull(SketchCamera.yawShowing(Vec3.UP))

        val fullTurn = (2 * PI).toFloat()
        near(0.2f + fullTurn * 3, SketchCamera.nearestTurn(from = fullTurn * 3, target = 0.2f))
        near(-0.2f, SketchCamera.nearestTurn(from = 0f, target = fullTurn - 0.2f))
    }

    // Mesh

    @Test
    fun theMeshHasOneWallPerOutsideCellSidePerStoreyAndNoWallInside() {
        val mesh = SceneMesh.of(storeys(2))
        val walls = mesh.faces.filter { it.surface == Surface.WALL }
        val tops = mesh.faces.filter { it.surface == Surface.TOP }

        // The default footprint is 3 by 2: a perimeter of ten cell sides.
        assertEquals(10 * 2, walls.size)
        assertEquals(6 * 2, tops.size)
        assertEquals(4, mesh.faces.count { it.surface == Surface.FOUNDATION })
        assertEquals(setOf(0, 1), walls.mapTo(mutableSetOf()) { it.storey })
        for (wall in walls) {
            // Every wall stands on the edge of the footprint and faces away from the middle.
            val outward = Vec3(wall.center.x, 0f, wall.center.z) dot wall.normal
            assertTrue(outward > 0f, wall.toString())
            assertEquals(1f, wall.corners[3].y - wall.corners[0].y)
        }
    }

    @Test
    fun onlyRealOutlinesAreEdgesNotTheGridOfTheFootprint() {
        val mesh = SceneMesh.of(storeys(1))
        val front = mesh.faces.filter { it.surface == Surface.WALL && it.side == Side.FRONT }.sortedBy { it.center.x }

        assertEquals(3, front.size)
        // Bottom, right, top, left: only the two ends of the wall have a vertical edge.
        assertEquals(listOf(true, false, true, true), front.first().outline)
        assertEquals(listOf(true, false, true, false), front[1].outline)
        assertEquals(listOf(true, true, true, false), front.last().outline)
        val roof = mesh.faces.filter { it.surface == Surface.TOP }
        assertEquals(10, roof.sumOf { face -> face.outline.count { it } })
    }

    @Test
    fun anotherFootprintReplacesTheRectangleWithoutAnythingElseChanging() {
        val ell = Footprint(setOf(FootprintCell(0, 0), FootprintCell(1, 0), FootprintCell(0, 1)))
        val demo = DemoAssessments.unverifiedExpansion
        val result = engine.evaluate(demo)
        val rectangle = buildingSceneOf(demo, result)
        val shaped = buildingSceneOf(demo, result, ell)

        assertEquals(rectangle.copy(footprint = ell), shaped)
        val mesh = SceneMesh.of(shaped)
        // An L of three cells has a perimeter of eight cell sides.
        assertEquals(8 * shaped.drawnStoreys, mesh.faces.count { it.surface == Surface.WALL })
        assertEquals(shaped.pins.size, mesh.anchors.size)
        assertFailsWith<IllegalArgumentException> { Footprint(emptySet()) }
        assertFailsWith<IllegalArgumentException> { Footprint.rectangle(7, 7) }
    }

    @Test
    fun declaredFeaturesAddTheirOwnFacesAndOnlyThen() {
        val plain = SceneMesh.of(storeys(2))
        val withLoad =
            SceneMesh.of(
                sceneOf(
                    BuildingAssessment(
                        id = "a1",
                        title = "T",
                        profile =
                            BuildingProfile(
                                storeys = 2,
                                history =
                                    BuildingHistory(
                                        heavyLoadAdded = Answer.YES,
                                        addedLoadIsOnAnUpperFloor = Answer.YES,
                                        supportRemovedOrOpened = Answer.YES,
                                    ),
                            ),
                    ),
                ),
            )

        assertEquals(0, plain.faces.count { it.surface == Surface.LOAD || it.surface == Surface.NEIGHBOUR })
        assertEquals(0, plain.faces.count { it.hasOpening })
        assertEquals(5, withLoad.faces.count { it.surface == Surface.LOAD })
        val opening = withLoad.faces.single { it.hasOpening }
        assertEquals(Side.FRONT, opening.side)
        assertEquals(0, opening.storey)
        assertFalse(opening.hasWindow)
    }

    // Frame: ordering, rising, exploding

    @Test
    fun facesArePaintedFromTheFarthestToTheNearestAtEveryAngle() {
        val mesh = SceneMesh.of(storeys(3))
        for (yaw in listOf(0f, 0.6f, 1.9f, 3.3f, 4.4f, -0.62f)) {
            for (pitch in listOf(SketchCamera.MIN_PITCH, 0.47f, SketchCamera.MAX_PITCH)) {
                val frame = frame(mesh, SketchCamera(yaw, pitch))
                val depths = frame.faces.map { it.depth }

                assertEquals(depths.sorted(), depths, "yaw $yaw pitch $pitch")
                // What is nearest is painted last, so it covers what is behind it.
                val nearest = frame.faces.last()
                assertTrue(frame.faces.all { it.depth <= nearest.depth })
                assertTrue(frame.faces.filter { it.face.surface == Surface.TOP }.all { it.isFrontFacing })
            }
        }
    }

    @Test
    fun theFrontWallIsNearerThanTheBackWallFromTheFrontAndFartherFromBehind() {
        val mesh = SceneMesh.of(storeys(1))

        fun depthOf(
            side: Side,
            yaw: Float,
        ) = frame(mesh, SketchCamera(yaw = yaw))
            .faces
            .filter {
                it.face.side == side && it.face.surface == Surface.WALL
            }.maxOf { it.depth }

        assertTrue(depthOf(Side.FRONT, yaw = 0f) > depthOf(Side.BACK, yaw = 0f))
        assertTrue(depthOf(Side.FRONT, yaw = PI.toFloat()) < depthOf(Side.BACK, yaw = PI.toFloat()))
        val fromFront = frame(mesh, SketchCamera(yaw = 0f))
        assertTrue(fromFront.faces.filter { it.face.side == Side.FRONT }.all { it.isFrontFacing })
        assertTrue(fromFront.faces.filter { it.face.side == Side.BACK }.none { it.isFrontFacing })
    }

    @Test
    fun aFaceTurnedToTheLightIsBrighterThanOneTurnedAway() {
        val faces = frame(SceneMesh.of(storeys(1))).faces

        fun light(side: Side) = faces.first { it.face.side == side && it.face.surface == Surface.WALL }.light

        val roof = faces.first { it.face.surface == Surface.TOP }.light
        assertTrue(roof > light(Side.FRONT))
        assertTrue(light(Side.FRONT) > light(Side.RIGHT))
        assertEquals(SceneFrame.AMBIENT, light(Side.RIGHT))
        assertTrue(faces.all { it.light in SceneFrame.AMBIENT..1f })
    }

    @Test
    fun aStoreyThatHasNotRisenIsNotDrawnAndARisingOneIsCutAtItsHeight() {
        val mesh = SceneMesh.of(storeys(3))
        val pose = FramePose(height = 1.4f)

        val frame = frame(mesh, height = 1.4f)

        assertEquals(
            setOf(0, 1),
            frame.faces
                .filter {
                    it.face.surface == Surface.WALL
                }.mapTo(mutableSetOf()) { it.face.storey },
        )
        near(1.4f, SceneFrame.placed(Vec3(0f, 2f, 0f), storey = 1, pose).y)
        near(1f, SceneFrame.placed(Vec3(0f, 1f, 0f), storey = 0, pose).y)
        // What does not belong to a storey, like the foundation, stays where it is.
        near(-0.3f, SceneFrame.placed(Vec3(0f, -0.3f, 0f), storey = -1, pose).y)
    }

    @Test
    fun explodingLiftsEachStoreyByItsOwnShareAndLeavesTheGroundStoreyInPlace() {
        val joined = FramePose(height = 3f, explode = 0f)
        val half = FramePose(height = 3f, explode = 0.5f)
        val apart = FramePose(height = 3f, explode = 1f)
        val roofOf = { storey: Int -> Vec3(0f, storey + 1f, 0f) }

        for (storey in 0..2) {
            near(storey + 1f, SceneFrame.placed(roofOf(storey), storey, joined).y)
            near(storey + 1f + storey * SceneMesh.EXPLODE_GAP / 2f, SceneFrame.placed(roofOf(storey), storey, half).y)
            near(storey + 1f + storey * SceneMesh.EXPLODE_GAP, SceneFrame.placed(roofOf(storey), storey, apart).y)
        }
        // The gap between two storeys is the same wherever they are.
        val gap = SceneFrame.placed(Vec3(0f, 2f, 0f), 2, apart).y - SceneFrame.placed(Vec3(0f, 2f, 0f), 1, apart).y
        near(SceneMesh.EXPLODE_GAP, gap)
    }

    @Test
    fun theBuildingStaysInsideThePictureAtEveryAngleEvenLiftedApart() {
        val mesh = SceneMesh.of(storeys(BuildingScene.MAX_DRAWN_STOREYS))
        for (yaw in listOf(0f, 0.8f, 1.6f, 2.4f, 3.2f, 4f, 4.8f, 5.6f)) {
            for (pitch in listOf(SketchCamera.MIN_PITCH, SketchCamera.MAX_PITCH)) {
                val frame = frame(mesh, SketchCamera(yaw, pitch), explode = 1f)
                val points = frame.faces.filter { it.face.surface != Surface.NEIGHBOUR }.flatMap { it.points }

                assertTrue(points.all { it.x in 0f..frame.width && it.y in 0f..frame.height }, "yaw $yaw pitch $pitch")
            }
        }
    }

    // Pins

    @Test
    fun aPinIsVisibleWhileItsSurfaceFacesTheViewerAndHiddenWhenItTurnsAway() {
        val demo = DemoAssessments.unverifiedExpansion
        val scene = buildingSceneOf(demo, engine.evaluate(demo))
        val mesh = SceneMesh.of(scene)
        val wall = scene.pins.indexOfFirst { it.element == ElementType.WALL }
        val foundation = scene.pins.indexOfFirst { it.element == ElementType.FOUNDATION }
        assertTrue(wall >= 0 && foundation >= 0)

        fun visible(
            index: Int,
            yaw: Float,
        ) = frame(mesh, SketchCamera(yaw = yaw)).pins[index].isVisible

        // The wall finding is pinned on the right side of the building.
        assertTrue(visible(wall, yaw = -quarterTurn))
        assertTrue(visible(wall, yaw = SketchCamera.DEFAULT_YAW))
        assertFalse(visible(wall, yaw = quarterTurn))
        // What is below the ground is a ghost from every side, so its pin never hides.
        for (yaw in listOf(0f, quarterTurn, 2 * quarterTurn, 3 * quarterTurn)) assertTrue(visible(foundation, yaw))
    }

    @Test
    fun pinsKeepTheOrderOfTheFindingsAndNeverSitOnTopOfEachOther() {
        val demo = DemoAssessments.unverifiedExpansion
        val scene = buildingSceneOf(demo, engine.evaluate(demo))
        val mesh = SceneMesh.of(scene)
        for (yaw in listOf(SketchCamera.DEFAULT_YAW, 0f, 1.2f, 2.9f, 4.1f)) {
            val pins = frame(mesh, SketchCamera(yaw = yaw)).pins

            assertEquals(scene.pins.indices.toList(), pins.map { it.index })
            for (first in pins) {
                for (second in pins) {
                    if (first !== second) assertTrue(first.position.distanceTo(second.position) >= 28f, "yaw $yaw")
                }
            }
        }
    }

    @Test
    fun aPinFollowsItsStoreyWhenTheStoreysAreLiftedApart() {
        val scene =
            sceneOf(
                BuildingAssessment(
                    id = "a1",
                    title = "T",
                    profile = BuildingProfile(storeys = 3, hasVerticalExpansion = Answer.YES),
                ),
            )
        val mesh = SceneMesh.of(scene)
        val expansion = scene.pins.indexOfFirst { it.element == ElementType.EXPANSION }
        assertTrue(expansion >= 0)

        // Measured from the ground in world units, because lifting the storeys apart also zooms out.
        fun heightAboveGround(frame: SceneFrame) =
            (frame.project(Vec3(0f, 0f, 0f)).y - frame.pins[expansion].anchor.y) / frame.scale

        val joined = heightAboveGround(frame(mesh))
        val apart = heightAboveGround(frame(mesh, explode = 1f))

        // The top storey of three is lifted by two gaps; on screen that height is foreshortened by the tilt.
        assertTrue(apart > joined + SceneMesh.EXPLODE_GAP, "$joined then $apart")
    }

    // Detail that must not turn to noise, and the outline of the shadow

    @Test
    fun timberBoardsFollowTheSizeOnScreenToo() {
        assertEquals(0, boardsFor(storeyDp = 20f))
        assertEquals(12, boardsFor(storeyDp = 400f))
        var previous = 0
        for (size in 10..400 step 10) {
            val boards = boardsFor(size.toFloat())
            assertTrue(boards >= previous)
            // A wall face is SceneMesh.CELL storeys wide; a board is never narrower than about ten dp.
            if (boards > 0) assertTrue(size * SceneMesh.CELL / boards >= 10f)
            previous = boards
        }
    }

    @Test
    fun textureDensityFollowsTheSizeOnScreen() {
        assertEquals(0, coursesFor(storeyDp = 20f, coarse = false))
        assertEquals(4, coursesFor(storeyDp = 40f, coarse = false))
        assertEquals(10, coursesFor(storeyDp = 400f, coarse = false))
        assertEquals(0, coursesFor(storeyDp = 40f, coarse = true))
        assertEquals(6, coursesFor(storeyDp = 400f, coarse = true))
        var previous = 0
        for (size in 10..400 step 10) {
            val courses = coursesFor(size.toFloat(), coarse = false)
            assertTrue(courses >= previous)
            // Never thinner than about nine dp a course, however far it is zoomed out.
            if (courses > 0) assertTrue(size / courses.toFloat() >= 9f)
            previous = courses
        }
    }

    @Test
    fun theHullGoesAroundEveryPoint() {
        val square = listOf(ScreenPoint(0f, 0f), ScreenPoint(4f, 0f), ScreenPoint(4f, 4f), ScreenPoint(0f, 4f))
        val inside = listOf(ScreenPoint(2f, 2f), ScreenPoint(1f, 3f), ScreenPoint(2f, 0f))

        val hull = convexHull(square + inside + square)

        assertEquals(square.toSet(), hull.toSet())
        assertEquals(4, hull.size)
    }

    // Fit: the building fills the picture, whatever its height

    @Test
    fun aLowHomeFillsTheWidthAndGetsAWiderPictureThanATallOne() {
        val low = SceneMesh.of(storeys(1))
        val tall = SceneMesh.of(storeys(BuildingScene.MAX_DRAWN_STOREYS))

        assertTrue(low.aspect > tall.aspect)
        assertTrue(low.aspect in SceneMesh.MIN_ASPECT..SceneMesh.MAX_ASPECT)
        assertEquals(SceneMesh.MIN_ASPECT, tall.aspect)

        // In a picture of its own aspect, the one-storey building spans most of the width.
        val width = 800f
        val frame = SceneFrame.of(low, FramePose(height = 1f), width, width / low.aspect, pinSpacing = 28f)
        val xs =
            frame.faces
                .filter { it.face.surface == Surface.WALL }
                .flatMap { it.points }
                .map { it.x }
        assertTrue(xs.max() - xs.min() > 0.6f * width, "spans ${xs.max() - xs.min()} of $width")
    }

    @Test
    fun thePictureIsCentredOnWhatIsDrawnAndFollowsTheStoreysWhenTheyAreLiftedApart() {
        val mesh = SceneMesh.of(storeys(3))

        val joined = frame(mesh)
        val apart = frame(mesh, explode = 1f)

        near((3f - SceneMesh.FOUNDATION_DEPTH) / 2f, joined.centerHeight)
        near((3f + 2 * SceneMesh.EXPLODE_GAP - SceneMesh.FOUNDATION_DEPTH) / 2f, apart.centerHeight)
        // Lifted apart it needs more room, so it is drawn smaller, not cut off.
        assertTrue(apart.scale < joined.scale)
    }

    @Test
    fun gutterWidthLeavesTheBuildingUnchangedAndNarrowerFitMakesItSmaller() {
        val mesh = SceneMesh.of(storeys(1))
        val whole = SceneFrame.of(mesh, FramePose(height = 1f), 1000f, 420f, pinSpacing = 28f)
        val withGutters = SceneFrame.of(mesh, FramePose(height = 1f), 1000f, 420f, pinSpacing = 28f, fitWidth = 300f)

        assertTrue(withGutters.scale < whole.scale)
        val xs =
            withGutters.faces
                .filter { it.face.surface == Surface.WALL }
                .flatMap { it.points }
                .map { it.x }
        // Still in the middle of the frame, and inside the part it was fitted to.
        assertTrue(xs.min() >= 350f && xs.max() <= 650f, "from ${xs.min()} to ${xs.max()}")
    }

    // Labels beside the building

    private fun pinAt(
        index: Int,
        x: Float,
        y: Float,
    ) = FramePin(index, ScreenPoint(x, y), ScreenPoint(x, y), isVisible = true)

    @Test
    fun labelsGoToTheSideOfTheirPinAndNeverOverlap() {
        val pins = listOf(pinAt(0, 300f, 100f), pinAt(1, 320f, 104f), pinAt(2, 700f, 100f), pinAt(3, 310f, 108f))
        val heights = listOf(40f, 40f, 40f, 40f)

        val boxes = assertNotNull(layoutPinLabels(pins, heights, frameWidth = 1000f, frameHeight = 400f, gap = 6f))

        assertEquals(listOf(0, 1, 2, 3), boxes.map { it.index })
        assertEquals(listOf(true, true, false, true), boxes.map { it.onLeft })
        for (side in listOf(true, false)) {
            val stack = boxes.filter { it.onLeft == side }.sortedBy { it.top }
            stack.zipWithNext().forEach { (upper, lower) -> assertTrue(lower.top >= upper.bottom + 6f - 1e-3f) }
            assertTrue(stack.all { it.top >= 0f && it.bottom <= 400f })
        }
        // Top to bottom in the order of the pins, so no two leader lines cross.
        val left = boxes.filter { it.onLeft }.sortedBy { it.top }.map { it.index }
        assertEquals(listOf(0, 1, 3), left)
        // The lone label on the right sits level with its pin.
        near(100f, boxes[2].middle)
    }

    @Test
    fun labelsNearTheBottomArePushedUpInsteadOfLeavingThePicture() {
        val pins = listOf(pinAt(0, 100f, 380f), pinAt(1, 110f, 390f), pinAt(2, 120f, 395f))

        val boxes = assertNotNull(layoutPinLabels(pins, listOf(50f, 50f, 50f), 1000f, 400f, gap = 10f))

        assertEquals(400f, boxes.maxOf { it.bottom })
        assertTrue(boxes.minOf { it.top } >= 0f)
        boxes.sortedBy { it.top }.zipWithNext().forEach { (upper, lower) ->
            assertTrue(lower.top >= upper.bottom + 10f - 1e-3f)
        }
    }

    @Test
    fun whenTheLabelsDoNotFitThereAreNone() {
        val crowded = (0 until 9).map { pinAt(it, 100f, 50f + it * 10f) }

        assertNull(layoutPinLabels(crowded, List(9) { 50f }, 1000f, 400f, gap = 6f))
        assertEquals(emptyList(), layoutPinLabels(emptyList(), emptyList(), 1000f, 400f, gap = 6f))
    }

    @Test
    fun onlyAWideSketchHasGuttersForLabels() {
        assertEquals(0f, labelGutterDp(420f))
        assertEquals(0f, labelGutterDp(LABELS_MIN_WIDTH_DP - 1f))
        assertTrue(labelGutterDp(LABELS_MIN_WIDTH_DP) >= 150f)
        assertEquals(230f, labelGutterDp(1400f))
        // What is left in the middle is always enough for the building.
        for (width in listOf(760f, 840f, 980f)) assertTrue(width - 2 * labelGutterDp(width) >= 440f)
    }

    // Tall buildings

    @Test
    fun aFiveStoreyBuildingIsDrawnStoreyByStoreyAndStaysInThePictureLiftedApart() {
        val scene = storeys(5)
        val mesh = SceneMesh.of(scene)

        assertEquals(5, scene.drawnStoreys)
        assertEquals(5, BuildingScene.MAX_DRAWN_STOREYS)
        assertEquals(
            setOf(0, 1, 2, 3, 4),
            mesh.faces.filter { it.surface == Surface.WALL }.mapTo(mutableSetOf()) { it.storey },
        )
        assertEquals(SceneMesh.MIN_ASPECT, mesh.aspect)
        // A taller one is still drawn with five, and says its real number of storeys.
        assertEquals(5, storeys(9).drawnStoreys)
        assertEquals(9, storeys(9).storeys)

        val width = 560f
        for (explode in listOf(0f, 1f)) {
            for (yaw in listOf(SketchCamera.DEFAULT_YAW, 0.9f, 2.4f, 4f)) {
                for (pitch in listOf(SketchCamera.MIN_PITCH, SketchCamera.DEFAULT_PITCH, SketchCamera.MAX_PITCH)) {
                    val frame =
                        SceneFrame.of(
                            mesh,
                            FramePose(SketchCamera(yaw, pitch), 5f, explode),
                            width,
                            width / mesh.aspect,
                            28f,
                        )
                    val points = frame.faces.flatMap { it.points }
                    assertTrue(
                        points.all { it.x in 0f..frame.width && it.y in 0f..frame.height },
                        "explode $explode yaw $yaw pitch $pitch",
                    )
                }
            }
        }
        val apart = SceneFrame.of(mesh, FramePose(height = 5f, explode = 1f), width, width / mesh.aspect, 28f)
        // The top storey is lifted by four gaps, and each storey keeps a storey's height on screen.
        near(5f + 4 * SceneMesh.EXPLODE_GAP, SceneFrame.placed(Vec3(0f, 5f, 0f), 4, apart.pose).y)
        assertTrue(apart.scale > 20f, "a storey is still ${apart.scale} px high")
    }

    @Test
    fun theFiveStoreyDemoCaseGetsAPinForEveryFindingAndRoomForItsLabels() {
        val demo = DemoAssessments.all.single { it.id == "demo-multi-family" }
        val result = engine.evaluate(demo)
        val scene = buildingSceneOf(demo, result)
        val mesh = SceneMesh.of(scene)
        val frame = SceneFrame.of(mesh, FramePose(height = 5f), 900f, 480f, pinSpacing = 28f, fitWidth = 520f)

        assertEquals(5, scene.drawnStoreys)
        assertTrue(SceneFeature.OPEN_GROUND_FLOOR in scene.features && SceneFeature.ADDED_LOAD_ON_TOP in scene.features)
        assertEquals(result.findings.size, frame.pins.size)
        assertTrue(frame.pins.all { it.position.x in 0f..900f && it.position.y in 0f..480f })
        val labels = assertNotNull(layoutPinLabels(frame.pins, List(frame.pins.size) { 44f }, 900f, 480f, gap = 6f))
        assertEquals(frame.pins.size, labels.size)
    }
}
