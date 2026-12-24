package io.github.rachitp.swatter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.rachitp.swatter.core.Analyzer
import io.github.rachitp.swatter.core.AppSnapshot
import io.github.rachitp.swatter.core.CleanupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import kotlin.math.abs

/**
 * Draws the clean-up screen for the README and fails when the pictures in docs/ no longer match the app.
 *
 * After changing the screen, redraw them with `./gradlew :app:testDebugUnitTest -PupdateScreenshots`.
 * Each run also leaves what it drew in app/build/screenshots/.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ReadmeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-20T12:00:00Z").toEpochMilli()
    private val minute = 60_000L
    private val day = 24 * 60 * minute
    private val mb = 1024L * 1024

    /** Made-up apps, ranked by the real rules. */
    private val apps = Analyzer.rank(
        listOf(
            AppSnapshot("com.example.cleaner", "Super Cleaner", now - 30 * day, false, true, false, now - 20_000, 40 * mb),
            AppSnapshot("com.example.bubble", "Bubble Game", now - 3 * day, false, false, true, now - 2 * day, 900 * mb),
            AppSnapshot("com.example.notes", "Notes", now - 200 * day, false, false, true, now - 5 * day, 12 * mb),
        ),
        now,
    )
    private val icons = mapOf(
        "com.example.cleaner" to icon("S", 0xFF00897B.toInt()),
        "com.example.bubble" to icon("B", 0xFF8E24AA.toInt()),
        "com.example.notes" to icon("N", 0xFF3949AB.toInt()),
    )

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h740dp-xhdpi")
    fun english() = check("screenshot-cleanup.png")

    @Test
    @Config(qualifiers = "hi-rIN-w360dp-h740dp-xhdpi")
    fun hindi() = check("screenshot-cleanup-hi.png")

    private fun check(name: String) {
        compose.setContent {
            SwatterTheme {
                CleanupScreen(CleanupState.Ready(apps, usageAccessGranted = true), iconFor = icons::get, onRemove = {}, onClose = {})
            }
        }
        val drawn = compose.onRoot().captureToImage().asAndroidBitmap()
        save(drawn, File("build/screenshots/$name"))
        val saved = File("../docs/$name")
        if (System.getProperty("swatter.updateScreenshots") == "true") save(drawn, saved)

        val hint = "docs/$name is out of date. Redraw it: ./gradlew :app:testDebugUnitTest -PupdateScreenshots"
        assertTrue(hint, saved.exists())
        val expected = BitmapFactory.decodeFile(saved.path)
        assertEquals(hint, expected.width to expected.height, drawn.width to drawn.height)
        val changed = changedShare(expected, drawn)
        assertTrue("$hint (${"%.2f".format(changed * 100)}% of pixels differ)", changed < 0.001)
    }

    /** Share of pixels that differ visibly; small colour differences come from anti-aliasing. */
    private fun changedShare(a: Bitmap, b: Bitmap): Double {
        fun pixels(x: Bitmap) = IntArray(x.width * x.height).also { x.getPixels(it, 0, x.width, 0, 0, x.width, x.height) }
        val (pa, pb) = pixels(a) to pixels(b)
        val changed = pa.indices.count { i ->
            maxOf(
                abs(Color.red(pa[i]) - Color.red(pb[i])),
                abs(Color.green(pa[i]) - Color.green(pb[i])),
                abs(Color.blue(pa[i]) - Color.blue(pb[i])),
            ) > 32
        }
        return changed.toDouble() / pa.size
    }

    private fun save(bitmap: Bitmap, file: File) {
        file.parentFile!!.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun icon(letter: String, color: Int): ImageBitmap {
        val bitmap = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        Canvas(bitmap).apply {
            drawRoundRect(0f, 0f, 112f, 112f, 28f, 28f, paint)
            paint.apply {
                this.color = Color.WHITE
                textSize = 64f
                textAlign = Paint.Align.CENTER
            }
            drawText(letter, 56f, 79f, paint)
        }
        return bitmap.asImageBitmap()
    }
}
