package strings

import com.sdercolin.vlabeler.ui.string.ClickableTag
import com.sdercolin.vlabeler.ui.string.extractClickables
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests for [extractClickables].
 */
class ClickableTagTest {

    @Test
    fun testExtractKnownAndUnknownTags() {
        var editClicked = 0
        var openClicked = 0
        val tags = listOf(
            ClickableTag("edit") { editClicked++ },
            ClickableTag("open") { openClicked++ },
        )

        val result = extractClickables(
            text = "เปิด @edit{โฟลเดอร์นี้} หรือติดตั้ง @open{FFmpeg} และ @unknown{คงไว้}",
            tags = tags,
        )

        assertEquals("เปิด โฟลเดอร์นี้ หรือติดตั้ง FFmpeg และ @unknown{คงไว้}", result.text)
        assertEquals(2, result.clickables.size)
        assertEquals("โฟลเดอร์นี้", result.clickables[0].first)
        assertEquals("FFmpeg", result.clickables[1].first)

        result.clickables[0].second()
        result.clickables[1].second()
        assertEquals(1, editClicked)
        assertEquals(1, openClicked)
    }

    @Test
    fun testPlainTextAndEmptyTags() {
        val plain = extractClickables("ข้อความธรรมดา", listOf(ClickableTag("edit") {}))
        assertEquals("ข้อความธรรมดา", plain.text)
        assertEquals(0, plain.clickables.size)

        val noTags = extractClickables("ข้อความ @edit{ทดสอบ}", emptyList())
        assertEquals("ข้อความ @edit{ทดสอบ}", noTags.text)
        assertEquals(0, noTags.clickables.size)
    }
}
