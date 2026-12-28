import com.sdercolin.vlabeler.util.containsFileRecursively
import com.sdercolin.vlabeler.util.findUnusedFile
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests for [containsFileRecursively] and [findUnusedFile].
 */
class FileUtilTest {

    private val testRoot = File("tmp").absoluteFile

    @Test
    fun testFindUnusedFileNoExisting() {
        val root = testRoot
        val baseName = "base.kt"
        val unusedFilePath = root.findUnusedFile(baseName, setOf()).absolutePath
        assertEquals(root.resolve("base.kt").absolutePath, unusedFilePath)
    }

    @Test
    fun testFindUnusedFileExisting() {
        val root = testRoot
        val baseName = "base.kt"
        val existingFilePath = root.resolve("base.kt").absolutePath
        val unusedFilePath = root.findUnusedFile(baseName, setOf(existingFilePath)).absolutePath
        assertEquals(root.resolve("base.1.kt").absolutePath, unusedFilePath)
    }

    @Test
    fun testFindUnusedFileExistingMultiple() {
        val root = testRoot
        val baseName = "base.kt"
        val existingFilePaths = setOf(
            root.resolve("base.kt").absolutePath,
            root.resolve("base.1.kt").absolutePath,
            root.resolve("base.2.kt").absolutePath,
        )
        val unusedFilePath = root.findUnusedFile(baseName, existingFilePaths).absolutePath
        assertEquals(root.resolve("base.3.kt").absolutePath, unusedFilePath)
    }

    @Test
    fun testFindUnusedFileExistingMultipleWithGap() {
        val root = testRoot
        val baseName = "base.kt"
        val existingFilePaths = setOf(
            root.resolve("base.kt").absolutePath,
            root.resolve("base.1.kt").absolutePath,
            root.resolve("base.3.kt").absolutePath,
        )
        val unusedFilePath = root.findUnusedFile(baseName, existingFilePaths).absolutePath
        assertEquals(root.resolve("base.2.kt").absolutePath, unusedFilePath)
    }

    @Test
    fun testContainsFileRecursivelyDirectChild() {
        val parent = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin/vlabeler/util")
        val child = parent.resolve("File.kt")
        assertEquals(true, parent.containsFileRecursively(child))
    }

    @Test
    fun testContainsFileRecursivelyIndirectChild() {
        val parent = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin")
        val child = parent.resolve("vlabeler/util/File.kt")
        assertEquals(true, parent.containsFileRecursively(child))
    }

    @Test
    fun testContainsFileRecursivelyNotChild() {
        val parent = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin/vlabeler/ui")
        val child = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin/vlabeler/util/File.kt")
        assertEquals(false, parent.containsFileRecursively(child))
    }

    @Test
    fun testContainsFileRecursivelyNotChild2() {
        val parent = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin/vlabeler/ui")
        val child = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin")
        assertEquals(false, parent.containsFileRecursively(child))
    }

    @Test
    fun testContainsFileRecursivelyChildIsRelative() {
        val parent = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin/vlabeler/ui")
        val child = File("wav")
        assertEquals(false, parent.containsFileRecursively(child))
    }

    @Test
    fun testContainsFileRecursivelyParentIsRelative() {
        val parent = File("vlabeler")
        val child = testRoot.resolve("src/jvmMain/kotlin/com/sdercolin/vlabeler/ui")
        assertEquals(false, parent.containsFileRecursively(child))
    }
}
