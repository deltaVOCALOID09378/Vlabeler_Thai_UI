package com.sdercolin.vlabeler.repository

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.res.loadImageBitmap
import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.model.AppConf
import com.sdercolin.vlabeler.model.Project
import com.sdercolin.vlabeler.model.SampleInfo
import com.sdercolin.vlabeler.util.deleteRecursivelyLogged
import com.sdercolin.vlabeler.util.findUnusedFile
import com.sdercolin.vlabeler.util.getCacheDir
import com.sdercolin.vlabeler.util.parseJson
import com.sdercolin.vlabeler.util.stringifyJson
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.imageio.ImageIO

/**
 * Repository for charts.
 */
@Stable
object ChartRepository {

    private lateinit var cacheDirectory: File
    private val cacheParamsFile get() = cacheDirectory.resolve("params.json")
    private lateinit var cacheParams: ChartCacheParams
    private val cacheMapFile get() = cacheDirectory.resolve("map.json")
    private val cacheLock = Any()
    private var cacheMap: MutableMap<String, String> = mutableMapOf()
    private var existingCachePaths: MutableSet<String> = mutableSetOf()

    /**
     * @param appConf Current app configuration.
     * @param version Version of the painting algorithm.
     * @return true if previous cache is not consistent with current app configuration.
     */
    fun needReset(appConf: AppConf, version: Int): Boolean {
        if (!::cacheParams.isInitialized) return true
        val params = ChartCacheParams(version, appConf.painter)
        return params != cacheParams
    }

    /**
     * Initialize the repository.
     *
     * @param project Current project.
     * @param appConf Current app configuration.
     * @param version Version of the painting algorithm.
     */
    fun init(project: Project, appConf: AppConf, version: Int) {
        synchronized(cacheLock) {
            cacheDirectory = project.getCacheDir().resolve(CHARTS_CACHE_FOLDER_NAME)
            cacheDirectory.mkdirs()
            cacheParams = ChartCacheParams(
                version,
                appConf.painter,
            )
            val existingCacheParams = runCatching {
                cacheParamsFile.takeIf { it.exists() }?.readText()?.parseJson<ChartCacheParams>()
            }.getOrNull()
            if (existingCacheParams != cacheParams) {
                cacheDirectory.deleteRecursivelyLogged()
                cacheDirectory.mkdirs()
                cacheParamsFile.writeText(cacheParams.stringifyJson())
            }
            cacheMap = runCatching {
                cacheMapFile.takeIf { it.exists() }?.readText()?.parseJson<Map<String, String>>()?.toMutableMap()
            }.getOrNull() ?: mutableMapOf()
            existingCachePaths = cacheMap.values.map { cacheDirectory.resolve(it).absolutePath }.toMutableSet()
        }
    }

    /**
     * Get the waveform image of a chunk.
     */
    suspend fun getWaveform(sampleInfo: SampleInfo, channelIndex: Int, chunkIndex: Int): ImageBitmap {
        val file = getWaveformImageFile(sampleInfo, channelIndex, chunkIndex)
        waitingFile(file)
        return file.inputStream().buffered().use(::loadImageBitmap)
    }

    /**
     * Get the spectrogram image of a chunk.
     */
    suspend fun getSpectrogram(sampleInfo: SampleInfo, chunkIndex: Int): ImageBitmap {
        val file = getSpectrogramImageFile(sampleInfo, chunkIndex)
        waitingFile(file)
        return file.inputStream().buffered().use(::loadImageBitmap)
    }

    /**
     * Get the power graph image of a chunk.
     */
    suspend fun getPowerGraph(sampleInfo: SampleInfo, channelIndex: Int, chunkIndex: Int): ImageBitmap {
        val file = getPowerGraphImageFile(sampleInfo, channelIndex, chunkIndex)
        waitingFile(file)
        return file.inputStream().buffered().use(::loadImageBitmap)
    }

    /**
     * Get the fundamental image of a chunk
     */
    suspend fun getFundamentalGraph(sampleInfo: SampleInfo, chunkIndex: Int): ImageBitmap {
        val file = getFundamentalGraphImageFile(sampleInfo, chunkIndex)
        waitingFile(file)
        return file.inputStream().buffered().use(::loadImageBitmap)
    }

    private suspend fun waitingFile(file: File) {
        var waitedMs = 0L
        while (file.exists().not() || file.length() <= 0L) {
            if (waitedMs % 1000L == 0L) {
                Log.info("Waiting for $file to be created")
            }
            delay(WAIT_POLL_INTERVAL_MS)
            waitedMs += WAIT_POLL_INTERVAL_MS
            if (waitedMs >= WAIT_TIMEOUT_MS) {
                throw IllegalStateException("Timed out waiting for chart cache file: ${file.absolutePath}")
            }
        }
    }

    /**
     * Put the waveform image of a chunk.
     */
    fun putWaveform(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
        waveform: ImageBitmap,
    ) {
        val file = getWaveformImageFile(sampleInfo, channelIndex, chunkIndex)
        saveImage(waveform, file, sampleInfo.getCacheKey(KEY_WAVEFORM, channelIndex, chunkIndex))
    }

    /**
     * Put the spectrogram image of a chunk.
     */
    fun putSpectrogram(sampleInfo: SampleInfo, chunkIndex: Int, spectrogram: ImageBitmap) {
        val file = getSpectrogramImageFile(sampleInfo, chunkIndex)
        saveImage(spectrogram, file, sampleInfo.getCacheKey(KEY_SPECTROGRAM, chunkIndex))
    }

    /**
     * Put the power graph image of a chunk.
     */
    fun putPowerGraph(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
        powerGraph: ImageBitmap,
    ) {
        val file = getPowerGraphImageFile(sampleInfo, channelIndex, chunkIndex)
        saveImage(powerGraph, file, sampleInfo.getCacheKey(KEY_POWER_GRAPH, channelIndex, chunkIndex))
    }

    /**
     * Put the fundamental graph image of a chunk.
     */
    fun putFundamentalGraph(sampleInfo: SampleInfo, chunkIndex: Int, fundamentalGraph: ImageBitmap) {
        val file = getFundamentalGraphImageFile(sampleInfo, chunkIndex)
        saveImage(fundamentalGraph, file, sampleInfo.getCacheKey(KEY_FUNDAMENTAL_GRAPH, chunkIndex))
    }

    /**
     * Encode a Skia [Bitmap] directly to PNG bytes using Skia's native encoder.
     * Falls back to a safe [BufferedImage.TYPE_INT_ARGB] ImageIO write (never Skiko's
     * byte-backed [toBufferedImage], which triggers JDK 17 PNGImageWriter signed-byte OOB).
     */
    internal fun encodeBitmapToPng(bitmap: Bitmap): ByteArray {
        val skiaBytes = Image.makeFromBitmap(bitmap).use { skiaImage ->
            skiaImage.encodeToData(EncodedImageFormat.PNG)?.use { it.bytes }
        }
        if (skiaBytes != null && skiaBytes.isNotEmpty()) {
            return skiaBytes
        }
        val width = maxOf(1, bitmap.width)
        val height = maxOf(1, bitmap.height)
        val buffered = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                pixels[rowOffset + x] = bitmap.getColor(x, y)
            }
        }
        buffered.setRGB(0, 0, width, height, pixels, 0, width)
        return ByteArrayOutputStream().use { out ->
            ImageIO.write(buffered, EXTENSION, out)
            out.toByteArray()
        }
    }

    private fun saveImage(image: ImageBitmap, file: File, cacheKey: String) {
        val parent = file.parentFile
        if (parent != null && parent.exists().not()) {
            parent.mkdirs()
        }
        val pngBytes = encodeBitmapToPng(image.asSkiaBitmap())
        val tempFile = File(parent ?: cacheDirectory, "${file.name}.tmp.${Thread.currentThread().id}")
        try {
            tempFile.outputStream().use { outputStream ->
                outputStream.write(pngBytes)
                outputStream.flush()
            }
            try {
                Files.move(
                    tempFile.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Exception) {
                Files.move(
                    tempFile.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
        synchronized(cacheLock) {
            cacheMap[cacheKey] = file.relativeTo(cacheDirectory).path.replace(File.separatorChar, '/')
            existingCachePaths.add(file.absolutePath)
            cacheDirectory.mkdirs()
            cacheMapFile.writeText(cacheMap.stringifyJson())
        }
        Log.debug("Written to $file")
    }

    /**
     * Get the target [File] for the waveform image of a chunk.
     */
    fun getWaveformImageFile(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
    ): File = synchronized(cacheLock) {
        cacheMap[sampleInfo.getCacheKey(KEY_WAVEFORM, channelIndex, chunkIndex)]
            ?.let { cacheDirectory.resolve(it) }
            ?.takeIf { it.isFile }
            ?: run {
                val modulePrefix = sampleInfo.moduleName.let { "${it}_" }
                val baseFileName =
                    "${modulePrefix}${sampleInfo.name}_${KEY_WAVEFORM}_${channelIndex}_$chunkIndex.$EXTENSION"
                cacheDirectory.findUnusedFile(
                    base = baseFileName,
                    existingAbsolutePaths = existingCachePaths,
                )
            }
    }

    /**
     * Get the target [File] for the spectrogram image of a chunk.
     */
    fun getSpectrogramImageFile(
        sampleInfo: SampleInfo,
        chunkIndex: Int,
    ): File = synchronized(cacheLock) {
        cacheMap[sampleInfo.getCacheKey(KEY_SPECTROGRAM, chunkIndex)]
            ?.let { cacheDirectory.resolve(it) }
            ?.takeIf { it.isFile }
            ?: run {
                val modulePrefix = sampleInfo.moduleName.let { "${it}_" }
                val baseFileName = "${modulePrefix}${sampleInfo.name}_${KEY_SPECTROGRAM}_$chunkIndex.$EXTENSION"
                cacheDirectory.findUnusedFile(
                    base = baseFileName,
                    existingAbsolutePaths = existingCachePaths,
                )
            }
    }

    /**
     * Get the target [File] for the power graph image of a chunk.
     */
    fun getPowerGraphImageFile(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
    ): File = synchronized(cacheLock) {
        cacheMap[sampleInfo.getCacheKey(KEY_POWER_GRAPH, channelIndex, chunkIndex)]
            ?.let { cacheDirectory.resolve(it) }
            ?.takeIf { it.isFile }
            ?: run {
                val modulePrefix = sampleInfo.moduleName.let { "${it}_" }
                val baseFileName =
                    "${modulePrefix}${sampleInfo.name}_${KEY_POWER_GRAPH}_${channelIndex}_$chunkIndex.$EXTENSION"
                cacheDirectory.findUnusedFile(
                    base = baseFileName,
                    existingAbsolutePaths = existingCachePaths,
                )
            }
    }

    /**
     * Get the target [File] for the fundamental graph image of a chunk.
     */
    fun getFundamentalGraphImageFile(
        sampleInfo: SampleInfo,
        chunkIndex: Int,
    ): File = synchronized(cacheLock) {
        cacheMap[sampleInfo.getCacheKey(KEY_FUNDAMENTAL_GRAPH, chunkIndex)]
            ?.let { cacheDirectory.resolve(it) }
            ?.takeIf { it.isFile }
            ?: run {
                val modulePrefix = sampleInfo.moduleName.let { "${it}_" }
                val baseFileName = "${modulePrefix}${sampleInfo.name}_${KEY_FUNDAMENTAL_GRAPH}_$chunkIndex.$EXTENSION"
                cacheDirectory.findUnusedFile(
                    base = baseFileName,
                    existingAbsolutePaths = existingCachePaths,
                )
            }
    }

    private fun SampleInfo.getCacheKey(vararg keys: Any): String {
        return (listOf(file) + keys).joinToString(separator = "//")
    }

    fun clear(project: Project) {
        synchronized(cacheLock) {
            cacheMap.clear()
            existingCachePaths.clear()
        }
        project.getCacheDir().resolve(CHARTS_CACHE_FOLDER_NAME).deleteRecursivelyLogged()
    }

    /**
     * Move the cache from the old cache directory to the new cache directory.
     */
    fun moveTo(oldCacheDirectory: File, newCacheDirectory: File, clearOld: Boolean) {
        Log.debug("Moving cache from $oldCacheDirectory to $newCacheDirectory")
        val oldDirectory = oldCacheDirectory.resolve(CHARTS_CACHE_FOLDER_NAME)
        if (oldDirectory.isDirectory.not()) return
        oldDirectory.copyRecursively(newCacheDirectory.resolve(CHARTS_CACHE_FOLDER_NAME), overwrite = true)
        if (clearOld) oldDirectory.deleteRecursivelyLogged()
    }

    private const val CHARTS_CACHE_FOLDER_NAME = "charts"
    private const val KEY_WAVEFORM = "waveform"
    private const val KEY_SPECTROGRAM = "spectrogram"
    private const val KEY_POWER_GRAPH = "power"
    private const val KEY_FUNDAMENTAL_GRAPH = "fundamental"
    private const val EXTENSION = "png"
    private const val WAIT_POLL_INTERVAL_MS = 15L
    private const val WAIT_TIMEOUT_MS = 60_000L
}

@Serializable
private data class ChartCacheParams(
    val algorithmVersion: Int,
    val painterConfig: AppConf.Painter,
)
