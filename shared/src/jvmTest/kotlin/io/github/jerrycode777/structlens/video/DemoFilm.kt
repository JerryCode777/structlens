package io.github.jerrycode777.structlens.video

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.File
import java.io.OutputStream
import javax.imageio.ImageIO
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Films the app as a test drives it: one frame of video for every 1/30 s the test's clock is moved on,
 * captured from the whole scene, with a soft mark drawn over it where a finger touches, and piped to
 * ffmpeg as an H.264 clip. The mark is the film's, never the app's. A scene that is not wanted is played
 * the same way without being captured, so that the scenes after it start where they would.
 */
@OptIn(ExperimentalTestApi::class)
internal class DemoFilm(
    private val ui: DesktopComposeUiTest,
    private val folder: File,
    private val wanted: Set<Int>,
    private val width: Int = WIDTH,
    private val height: Int = HEIGHT,
) {
    private val random = Random(SEED)
    private var reel: Reel? = null
    private var dryScene: Int? = null

    /** Where a finger is down now, in the scene's pixels, and the marks of touches that ended, fading. */
    private var finger: Offset? = null
    private val fading = mutableListOf<Pair<Offset, Int>>()

    /** The clock of the film, in frames since the run started; time moves on only through [frames]. */
    private var clockFrames = 0L

    /** Frames that are composed into the picture instead of the scene, as [compose] draws them. */
    var compose: ((BufferedImage) -> BufferedImage)? = null

    val filming: Boolean get() = reel != null

    /** Runs [script] as scene [number]: filmed into sceneNN.mp4 when it is wanted, played through otherwise. */
    fun scene(
        number: Int,
        script: DemoFilm.() -> Unit,
    ) {
        if (number in wanted) {
            reel = Reel(number)
        } else {
            dryScene = number
        }
        try {
            script()
        } catch (failure: Throwable) {
            reel?.let { r ->
                ImageIO.write(r.last ?: return@let, "png", File(folder, "scene%02d-failed.png".format(number)))
            }
            println(ui.onAllNodes(isRoot()).printToString(maxDepth = Int.MAX_VALUE))
            throw failure
        } finally {
            reel?.close()
            reel = null
            dryScene = null
        }
    }

    /** Whether a scene after [number] is still wanted, so the run has a reason to go on. */
    fun anyAfter(number: Int): Boolean = wanted.any { it > number }

    // ---- Time ----

    /** Moves the clock on by [count] frames of 1/30 s, capturing each one when filming. */
    fun frames(count: Int) {
        repeat(count) {
            val before = clockFrames * 1000 / FPS
            clockFrames++
            val after = clockFrames * 1000 / FPS
            ui.mainClock.advanceTimeBy(after - before, ignoreFrameDuration = true)
            reel?.capture()
            // The marks of touches age with the clock, filmed or not.
            fading.replaceAll { (at, age) -> at to age + 1 }
            fading.removeAll { it.second >= FADE_FRAMES }
        }
    }

    fun seconds(s: Double) = frames((s * FPS).roundToInt())

    /** A pause a person would take before they act, so a viewer can follow. */
    fun beat() = seconds(0.6 + random.nextDouble() * 0.6)

    /** A shorter pause, between taps of one gesture repeated: the second column after the first. */
    fun quickBeat() = seconds(0.3 + random.nextDouble() * 0.25)

    private fun pauseFor(pause: Pause) =
        when (pause) {
            Pause.FULL -> beat()
            Pause.QUICK -> quickBeat()
            Pause.NONE -> Unit
        }

    /** How long a person waits before a tap. */
    enum class Pause { FULL, QUICK, NONE }

    /** Films until [done] holds, for at most [maxSeconds]; fails if it never does. */
    fun until(
        what: String,
        maxSeconds: Double = 20.0,
        done: () -> Boolean,
    ) {
        val most = (maxSeconds * FPS).toInt()
        var n = 0
        while (!done()) {
            check(n++ < most) { "Waited $maxSeconds s for $what" }
            frames(1)
            // Work off the test's thread (files, the network) is given real time to finish.
            Thread.sleep(2)
        }
    }

    /**
     * Lets time pass without filming it until [done] holds, the clock still moving: a cut. Returns how many
     * seconds of the app's time were left out.
     */
    fun cutUntil(
        what: String,
        maxSeconds: Double,
        done: () -> Boolean,
    ): Double {
        val saved = reel
        reel = null
        val start = System.nanoTime()
        var skipped = 0
        try {
            while (!done()) {
                check((System.nanoTime() - start) / 1e9 < maxSeconds) { "Waited $maxSeconds s for $what" }
                frames(1)
                skipped++
                Thread.sleep(1000L / FPS)
            }
        } finally {
            reel = saved
        }
        val seconds = skipped / FPS.toDouble()
        note("cut at %.1f s: %.1f s of waiting for %s left out".format(clipSeconds, seconds, what))
        return seconds
    }

    /** Writes [line] into the notes of the scene being filmed (sceneNN-notes.txt), for whoever edits the film. */
    fun note(line: String) {
        reel?.notes?.add(line)
        println("Note: $line")
    }

    /** The current length of the clip being filmed, in seconds. */
    val clipSeconds: Double get() = (reel?.count ?: 0) / FPS.toDouble()

    // ---- Finding things ----

    /** A control that says [words], in its text or in what it tells a screen reader. */
    fun labelled(words: String): SemanticsMatcher =
        (hasText(words, substring = true) or hasContentDescription(words, substring = true)) and hasClickAction()

    fun exists(matcher: SemanticsMatcher): Boolean = ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    fun node(matcher: SemanticsMatcher): SemanticsNodeInteraction = ui.onAllNodes(matcher).onFirst()

    fun bounds(matcher: SemanticsMatcher): Rect = node(matcher).fetchSemanticsNode().boundsInWindow

    fun waitFor(
        matcher: SemanticsMatcher,
        maxSeconds: Double = 20.0,
    ) = until(matcher.description, maxSeconds) { exists(matcher) }

    // ---- Hands ----

    /** Taps the middle of the first node [matcher] finds, after a beat, with the finger shown. */
    fun tap(
        matcher: SemanticsMatcher,
        pause: Pause = Pause.FULL,
    ) {
        waitFor(matcher)
        pauseFor(pause)
        press(bounds(matcher).center)
        node(matcher).performClick()
        release()
    }

    /** Taps [local] inside the first node [matcher] finds, in that node's own pixels. */
    fun tapIn(
        matcher: SemanticsMatcher,
        local: Offset,
        pause: Pause = Pause.FULL,
    ) {
        waitFor(matcher)
        pauseFor(pause)
        press(bounds(matcher).topLeft + local)
        node(matcher).performTouchInput { click(local) }
        release()
    }

    /** Drags a finger inside the node [matcher] finds from [from] to [to], its own pixels, over [seconds]. */
    fun dragIn(
        matcher: SemanticsMatcher,
        from: Offset,
        to: Offset,
        seconds: Double = 0.6,
        pause: Pause = Pause.FULL,
    ) {
        waitFor(matcher)
        pauseFor(pause)
        val origin = bounds(matcher).topLeft
        finger = origin + from
        frames(PRESS_FRAMES)
        node(matcher).performTouchInput { down(from) }
        val steps = (seconds * FPS).roundToInt().coerceAtLeast(2)
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            val eased = t * t * (3 - 2 * t)
            val at = from + (to - from) * eased
            node(matcher).performTouchInput { moveTo(at) }
            finger = origin + at
            frames(1)
        }
        node(matcher).performTouchInput { up() }
        release()
    }

    /** Types [text] into the field [matcher] finds, a letter at a time. */
    fun type(
        matcher: SemanticsMatcher,
        text: String,
    ) {
        for (letter in text) {
            node(matcher).performTextInput(letter.toString())
            frames(TYPE_FRAMES + random.nextInt(3))
        }
    }

    private fun press(at: Offset) {
        finger = at
        frames(PRESS_FRAMES)
    }

    private fun release() {
        finger?.let { fading += it to 0 }
        finger = null
        frames(1)
    }

    // ---- The clip ----

    private inner class Reel(
        val number: Int,
    ) {
        private val file = File(folder, "scene%02d.mp4".format(number))
        private val process: Process
        private val pipe: OutputStream
        private val frame = BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_3BYTE_BGR)
        private val thumbs = mutableListOf<Pair<Int, BufferedImage>>()
        val notes = mutableListOf<String>()
        var count = 0
        var last: BufferedImage? = null

        init {
            folder.mkdirs()
            process =
                ProcessBuilder(
                    FFMPEG,
                    "-y",
                    "-loglevel",
                    "error",
                    "-f",
                    "rawvideo",
                    "-pix_fmt",
                    "bgr24",
                    "-s",
                    "${WIDTH}x$HEIGHT",
                    "-r",
                    "$FPS",
                    "-i",
                    "-",
                    "-an",
                    "-c:v",
                    "libx264",
                    "-preset",
                    "medium",
                    "-crf",
                    "18",
                    "-pix_fmt",
                    "yuv420p",
                    "-movflags",
                    "+faststart",
                    file.path,
                ).redirectErrorStream(true)
                    .redirectOutput(File(folder, "scene%02d.ffmpeg.log".format(number)))
                    .start()
            pipe = process.outputStream.buffered(1 shl 22)
        }

        fun capture() {
            val shot = ui.captureToImage().toAwtImage()
            val picture = compose?.invoke(shot) ?: shot
            val g = frame.createGraphics()
            g.drawImage(picture, 0, 0, WIDTH, HEIGHT, null)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            val sx = WIDTH / width.toFloat()
            val sy = HEIGHT / height.toFloat()

            fun mark(
                at: Offset,
                alpha: Float,
                grow: Float,
            ) {
                val p = transform(at, sx, sy)
                val r = TOUCH_RADIUS * grow
                g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha * 0.45f)
                g.color = Color.WHITE
                g.fillOval((p.x - r).toInt(), (p.y - r).toInt(), (2 * r).toInt(), (2 * r).toInt())
                g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha * 0.8f)
                g.color = Color(0x1F, 0x3A, 0x5F)
                g.stroke = BasicStroke(3f)
                g.drawOval((p.x - r).toInt(), (p.y - r).toInt(), (2 * r).toInt(), (2 * r).toInt())
            }
            finger?.let { mark(it, 1f, 1f) }
            for ((at, age) in fading) {
                val t = age / FADE_FRAMES.toFloat()
                mark(at, 1f - t, 1f + 0.5f * t)
            }
            g.dispose()
            pipe.write((frame.raster.dataBuffer as DataBufferByte).data)
            if (count % THUMB_EVERY == 0) {
                thumbs += count to frame.getSubimage(0, 0, WIDTH, HEIGHT).scaled(THUMB_W, THUMB_H)
            }
            count++
            if (count % LAST_EVERY == 0) last = frame.scaled(WIDTH, HEIGHT)
        }

        fun close() {
            last = frame.scaled(WIDTH, HEIGHT)
            pipe.close()
            check(process.waitFor() == 0) { "ffmpeg failed for scene $number" }
            writeSheet()
            val notesFile = File(folder, "scene%02d-notes.txt".format(number))
            notesFile.delete()
            if (notes.isNotEmpty()) notesFile.writeText(notes.joinToString("\n", postfix = "\n"))
            println("Scene $number: $count frames, ${"%.1f".format(count / FPS.toDouble())} s -> $file")
            concatAll()
        }

        private fun writeSheet() {
            val picks =
                if (thumbs.size <=
                    SHEET_CELLS
                ) {
                    thumbs
                } else {
                    List(SHEET_CELLS) { thumbs[it * (thumbs.size - 1) / (SHEET_CELLS - 1)] }
                }
            val rows = (picks.size + SHEET_COLUMNS - 1) / SHEET_COLUMNS
            val sheet = BufferedImage(SHEET_COLUMNS * THUMB_W, rows * (THUMB_H + 18), BufferedImage.TYPE_INT_RGB)
            val g = sheet.createGraphics()
            g.color = Color.DARK_GRAY
            g.fillRect(0, 0, sheet.width, sheet.height)
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, 12)
            picks.forEachIndexed { i, (at, image) ->
                val x = i % SHEET_COLUMNS * THUMB_W
                val y = i / SHEET_COLUMNS * (THUMB_H + 18)
                g.drawImage(image, x, y, null)
                g.color = Color.WHITE
                g.drawString("%.1f s".format(at / FPS.toDouble()), x + 4, y + THUMB_H + 14)
            }
            g.dispose()
            ImageIO.write(sheet, "png", File(folder, "scene%02d-sheet.png".format(number)))
        }
    }

    private fun transform(
        at: Offset,
        sx: Float,
        sy: Float,
    ): Offset = touchTransform?.invoke(at) ?: Offset(at.x * sx, at.y * sy)

    /** Where a point of the scene lands in the frame, when [compose] places the scene somewhere else. */
    var touchTransform: ((Offset) -> Offset)? = null

    /** Joins every scene filmed so far, in order, into draft.mp4. */
    private fun concatAll() {
        val clips = (1..9).map { File(folder, "scene%02d.mp4".format(it)) }.filter { it.exists() }
        val list = File(folder, "draft.txt")
        list.writeText(clips.joinToString("\n") { "file '${it.absolutePath}'" })
        val p =
            ProcessBuilder(
                FFMPEG,
                "-y",
                "-loglevel",
                "error",
                "-f",
                "concat",
                "-safe",
                "0",
                "-i",
                list.path,
                "-c",
                "copy",
                File(folder, "draft.mp4").path,
            ).redirectErrorStream(true)
                .redirectOutput(File(folder, "draft.ffmpeg.log"))
                .start()
        p.waitFor()
    }

    companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
        const val FPS = 30
        const val FFMPEG = "/opt/homebrew/bin/ffmpeg"
        private const val SEED = 7
        private const val PRESS_FRAMES = 4
        private const val FADE_FRAMES = 12
        private const val TYPE_FRAMES = 5
        private const val TOUCH_RADIUS = 26f
        private const val THUMB_W = 320
        private const val THUMB_H = 200
        private const val THUMB_EVERY = 15
        private const val LAST_EVERY = 30
        private const val SHEET_CELLS = 16
        private const val SHEET_COLUMNS = 4
    }
}

private fun BufferedImage.scaled(
    w: Int,
    h: Int,
): BufferedImage {
    val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
    val g = out.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    g.drawImage(this, 0, 0, w, h, null)
    g.dispose()
    return out
}
