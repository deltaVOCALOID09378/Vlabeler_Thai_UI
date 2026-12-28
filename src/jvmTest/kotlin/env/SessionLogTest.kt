package env

import com.sdercolin.vlabeler.env.Log
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Tests for portable Markdown session logging (`logs/log-dd-MM-yy_HH-mm-ss.md`).
 */
class SessionLogTest {

    @Test
    fun testResolveAppLogsDirectoryAlongsideExecutable() {
        val fakeAppDir = Files.createTempDirectory("vlabeler-app-test").toFile()
        try {
            val fakeExe = fakeAppDir.resolve("vLabeler.exe")
            val resolvedFromJpackage = Log.resolveAppLogsDirectory(
                jpackageAppPath = fakeExe.absolutePath,
                resourcePath = null,
                userDir = null,
            )
            assertEquals(fakeAppDir.resolve("logs").absolutePath, resolvedFromJpackage.absolutePath)

            val fakeResources = fakeAppDir.resolve("app").resolve("resources")
            val resolvedFromResources = Log.resolveAppLogsDirectory(
                jpackageAppPath = null,
                resourcePath = fakeResources.absolutePath,
                userDir = null,
            )
            assertEquals(fakeAppDir.resolve("logs").absolutePath, resolvedFromResources.absolutePath)
        } finally {
            fakeAppDir.deleteRecursively()
        }
    }

    @Test
    fun testSessionMarkdownLogFileNamingAndErrorCapture() {
        val tempRoot = Files.createTempDirectory("vlabeler-logs-test").toFile()
        val logsDir = tempRoot.resolve("logs")
        val fallbackDir = tempRoot.resolve("fallback-logs")
        try {
            val fixedTime = ZonedDateTime.of(2026, 12, 28, 9, 35, 12, 0, ZoneId.of("Asia/Bangkok"))
            val logFile = Log.initSessionMarkdownLog(
                preferredDir = logsDir,
                fallbackDir = fallbackDir,
                now = fixedTime,
            )
            assertNotNull(logFile)
            assertEquals("log-28-12-26_09-35-12.md", logFile.name)
            assertFalse(logFile.name.contains(':'), "Filename must be Windows-safe without ':'")
            assertEquals(logsDir.absolutePath, logFile.parentFile.absolutePath)

            // Verify collision avoidance does not overwrite existing log
            val secondCandidate = Log.createUniqueSessionLogFile(logsDir, fixedTime)
            assertEquals("log-28-12-26_09-35-12_2.md", secondCandidate.name)

            // Record info, warning, and exception
            Log.info("Session test started")
            Log.warn("Sample warning event")
            Log.error(IllegalStateException("Simulated runtime error"))
            Log.closeSession()

            val bytes = logFile.readBytes()
            // UTF-8 without BOM
            assertFalse(
                bytes.size >= 3 &&
                    bytes[0] == 0xEF.toByte() &&
                    bytes[1] == 0xBB.toByte() &&
                    bytes[2] == 0xBF.toByte(),
                "Session log should be UTF-8 without BOM",
            )
            val content = logFile.readText(Charsets.UTF_8)
            assertTrue(content.contains("# vLabeler Session Log — 28-12-26 09:35:12"))
            assertTrue(content.contains("Session test started"))
            assertTrue(content.contains("`[WARN]` Sample warning event"))
            assertTrue(content.contains("### [ERROR]"))
            assertTrue(content.contains("IllegalStateException: Simulated runtime error"))
            assertTrue(content.contains("## Session Summary"))
            assertTrue(content.contains("- **Errors:** 1"))
            assertTrue(content.contains("- **Warnings:** 1"))
        } finally {
            Log.closeSession()
            tempRoot.deleteRecursively()
        }
    }
}
