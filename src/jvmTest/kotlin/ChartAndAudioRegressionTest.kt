import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.sdercolin.vlabeler.io.Wave
import com.sdercolin.vlabeler.io.getSampleValueFromBuffer
import com.sdercolin.vlabeler.io.getSampleValueFromFrame
import com.sdercolin.vlabeler.io.toPower
import com.sdercolin.vlabeler.io.toSpectrogram
import com.sdercolin.vlabeler.model.AppConf
import com.sdercolin.vlabeler.model.palette.ColorPaletteDefinition
import com.sdercolin.vlabeler.model.palette.create
import com.sdercolin.vlabeler.repository.ChartRepository
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Regression tests for chart PNG encoding (JDK 17 signed-byte OOB fix),
 * color palette clamping, and zero-allocation audio/chart processing.
 */
class ChartAndAudioRegressionTest {

    @Test
    fun testEncodeBitmapToPngAvoidsSignedByteOob() {
        val bitmap = ImageBitmap(64, 64)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(64f, 64f)) {
            // 0xE6 (230 -> signed byte -26) and 0xF2 (default waveform color)
            drawRect(color = Color(0xFFE6E6E6), topLeft = Offset(0f, 0f), size = Size(32f, 64f))
            drawRect(color = Color(0xFFF2F2F2), topLeft = Offset(32f, 0f), size = Size(32f, 64f))
        }
        val pngBytes = ChartRepository.encodeBitmapToPng(bitmap.asSkiaBitmap())
        assertTrue(pngBytes.size > 8, "Encoded PNG bytes should not be empty")
        // Verify PNG magic signature: 89 50 4E 47 0D 0A 1A 0A
        assertEquals(0x89.toByte(), pngBytes[0])
        assertEquals(0x50.toByte(), pngBytes[1])
        assertEquals(0x4E.toByte(), pngBytes[2])
        assertEquals(0x47.toByte(), pngBytes[3])
        // Verify the encoded PNG decodes cleanly
        val decoded = ImageIO.read(ByteArrayInputStream(pngBytes))
        assertNotNull(decoded)
        assertEquals(64, decoded.width)
        assertEquals(64, decoded.height)
    }

    @Test
    fun testColorPaletteClampsOutOfRangeAndNaN() {
        val palette = ColorPaletteDefinition.presets.first().create()
        val edgeInputs = listOf(
            Float.NaN,
            Float.NEGATIVE_INFINITY,
            -10f,
            -0.001f,
            0f,
            0.5f,
            1f,
            1.001f,
            10f,
            Float.POSITIVE_INFINITY,
        )
        edgeInputs.forEach { value ->
            val color = palette.get(value)
            assertTrue(color.alpha in 0f..1f)
        }
    }

    @Test
    fun testSampleBufferDecodingMatchesFrameDecoding() {
        val sampleBytes = byteArrayOf(
            0x00, 0x00, // 0
            0xFF.toByte(), 0x7F, // +32767 (LE)
            0x00, 0x80.toByte(), // -32768 (LE)
            0xE6.toByte(), 0xE6.toByte(), // signed negative (LE)
            0x12, 0x34, 0x56, // 24-bit positive
            0xFE.toByte(), 0xDC.toByte(), 0xBA.toByte(), // 24-bit negative
        )
        // 16-bit mono/stereo LE & BE
        for (isBigEndian in listOf(false, true)) {
            val frameSize = 4 // 2 channels x 2 bytes
            val frame = sampleBytes.copyOfRange(0, frameSize)
            for (ch in 0..1) {
                val expected = getSampleValueFromFrame(frame, frameSize, ch, 2, isBigEndian)
                val actual = getSampleValueFromBuffer(sampleBytes, ch * 2, 2, isBigEndian)
                assertEquals(expected, actual, "Mismatch for 16-bit ch=$ch bigEndian=$isBigEndian")
            }
        }
        // 24-bit stereo LE & BE
        for (isBigEndian in listOf(false, true)) {
            val frameSize = 6 // 2 channels x 3 bytes
            val frame = sampleBytes.copyOfRange(8, 14)
            for (ch in 0..1) {
                val expected = getSampleValueFromFrame(frame, frameSize, ch, 2, isBigEndian)
                val actual = getSampleValueFromBuffer(sampleBytes, 8 + ch * 3, 3, isBigEndian)
                assertEquals(expected, actual, "Mismatch for 24-bit ch=$ch bigEndian=$isBigEndian")
            }
        }
    }

    @Test
    fun testSpectrogramAndPowerCalculation() {
        val sampleRate = 44100f
        val samples = FloatArray(4096) { i ->
            (sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0).toFloat()
        }
        val wave = Wave(listOf(Wave.Channel(samples)))
        val spectrogram = wave.toSpectrogram(AppConf.Spectrogram(), sampleRate)
        assertTrue(spectrogram.data.isNotEmpty())
        spectrogram.data.forEach { col ->
            col.forEach { intensity ->
                assertTrue(intensity in 0.0..1.0, "Intensity out of range: $intensity")
            }
        }
        val power = wave.toPower(AppConf.Power())
        assertEquals(1, power.data.size)
        assertTrue(power.data.first().isNotEmpty())
    }
}
