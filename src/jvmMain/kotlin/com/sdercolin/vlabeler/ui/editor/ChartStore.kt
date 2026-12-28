package com.sdercolin.vlabeler.ui.editor

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.io.MelScale
import com.sdercolin.vlabeler.io.NORMALIZED_SAMPLE_SIZE_IN_BITS
import com.sdercolin.vlabeler.io.Semitone
import com.sdercolin.vlabeler.io.loadSampleChunk
import com.sdercolin.vlabeler.model.AppConf
import com.sdercolin.vlabeler.model.Project
import com.sdercolin.vlabeler.model.SampleChunk
import com.sdercolin.vlabeler.model.SampleInfo
import com.sdercolin.vlabeler.model.palette.ColorPalette
import com.sdercolin.vlabeler.model.palette.create
import com.sdercolin.vlabeler.repository.ChartRepository
import com.sdercolin.vlabeler.repository.ColorPaletteRepository
import com.sdercolin.vlabeler.util.launchGcDelayed
import com.sdercolin.vlabeler.util.toColor
import com.sdercolin.vlabeler.util.toColorOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt

class ChartStore {

    @Immutable
    enum class ChartLoadingStatus {
        Loading,
        Loaded
    }

    private val waveformStatusList = mutableStateMapOf<Pair<Int, Int>, ChartLoadingStatus>()
    private val spectrogramStatusList = mutableStateMapOf<Int, ChartLoadingStatus>()
    private val powerGraphStatusList = mutableStateMapOf<Pair<Int, Int>, ChartLoadingStatus>()
    private val fundamentalGraphStatusList = mutableStateMapOf<Int, ChartLoadingStatus>()

    private var job: Job? = null

    fun getWaveformStatus(channelIndex: Int, chunkIndex: Int) = waveformStatusList[channelIndex to chunkIndex]
    fun getSpectrogramStatus(chunkIndex: Int) = spectrogramStatusList[chunkIndex]
    fun getPowerGraphStatus(channelIndex: Int, chunkIndex: Int) = powerGraphStatusList[channelIndex to chunkIndex]
    fun getFundamentalGraphStatus(chunkIndex: Int) = fundamentalGraphStatusList[chunkIndex]

    fun clear() {
        Log.info("ChartStore clear()")
        job?.cancel()
        job = null
        waveformStatusList.clear()
        spectrogramStatusList.clear()
        powerGraphStatusList.clear()
        fundamentalGraphStatusList.clear()
        launchGcDelayed()
    }

    private var currentSampleInfo: SampleInfo? = null

    fun prepareForNewLoading(
        project: Project,
        appConf: AppConf,
        sampleInfo: SampleInfo,
    ): Boolean {
        if (currentSampleInfo == sampleInfo && !ChartRepository.needReset(appConf, PAINTING_ALGORITHM_VERSION)) {
            return false
        }
        currentSampleInfo = sampleInfo
        job?.cancel()
        initializeStates(sampleInfo.chunkCount, sampleInfo.channels)
        ChartRepository.init(project, appConf, PAINTING_ALGORITHM_VERSION)
        return true
    }

    fun load(
        scope: CoroutineScope,
        project: Project,
        sampleInfo: SampleInfo,
        appConf: AppConf,
        density: Density,
        layoutDirection: LayoutDirection,
        startingChunkIndex: Int,
        onRenderProgress: suspend () -> Unit,
    ) {
        Log.info("ChartStore load(${sampleInfo.name})")
        job = scope.launch(Dispatchers.IO) {
            try {
                val reorderedChunkIndexes = reorderChunks(startingChunkIndex, sampleInfo.chunkCount)
                val colorPalette = ColorPaletteRepository.get(appConf.painter.spectrogram.colorPalette).create()
                reorderedChunkIndexes.forEach { chunkIndex ->
                    yield()

                    val chunk = if (hasCachedChunk(sampleInfo, chunkIndex)) {
                        null
                    } else {
                        loadSampleChunk(project, sampleInfo, appConf, chunkIndex, sampleInfo.chunkSize).getOrThrow()
                    }

                    repeat(sampleInfo.channels) { channelIndex ->
                        renderWaveform(
                            sampleInfo,
                            chunk,
                            channelIndex,
                            chunkIndex,
                            appConf,
                            density,
                            layoutDirection,
                            onRenderProgress,
                        )
                    }
                    if (sampleInfo.hasSpectrogram && appConf.painter.spectrogram.enabled) {
                        renderSpectrogram(
                            sampleInfo,
                            chunk,
                            chunkIndex,
                            appConf,
                            colorPalette,
                            onRenderProgress,
                        )
                    }
                    if (sampleInfo.hasPower && appConf.painter.power.enabled) {
                        repeat(sampleInfo.powerChannels) { channelIndex ->
                            renderPowerGraph(
                                sampleInfo,
                                chunk,
                                channelIndex,
                                chunkIndex,
                                appConf,
                                onRenderProgress,
                            )
                        }
                    }
                    if (sampleInfo.hasFundamental && appConf.painter.fundamental.enabled) {
                        renderFundamentalGraph(
                            sampleInfo,
                            chunk,
                            chunkIndex,
                            appConf,
                            onRenderProgress,
                        )
                    }
                }
                launchGcDelayed()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.error("Failed to render charts for sample ${sampleInfo.name}")
                Log.error(t)
            }
        }
    }

    suspend fun awaitLoad() = job?.join()

    private fun initializeStates(
        chunkCount: Int,
        channelCount: Int,
    ) {
        repeat(chunkCount) { chunkIndex ->
            repeat(channelCount) { channelIndex ->
                waveformStatusList[channelIndex to chunkIndex] = ChartLoadingStatus.Loading
            }
            spectrogramStatusList[chunkIndex] = ChartLoadingStatus.Loading
        }
    }

    private fun reorderChunks(
        startingChunkIndex: Int,
        chunkCount: Int,
    ): MutableList<Int> {
        val reorderedChunkIndexes = mutableListOf(startingChunkIndex)
        var radius = 1
        while (reorderedChunkIndexes.size < chunkCount) {
            listOf(startingChunkIndex - radius, startingChunkIndex + radius)
                .filter { it in 0 until chunkCount }
                .forEach { reorderedChunkIndexes.add(it) }
            radius++
        }
        return reorderedChunkIndexes
    }

    fun hasCachedSample(sampleInfo: SampleInfo): Boolean {
        repeat(sampleInfo.chunkCount) {
            if (!hasCachedChunk(sampleInfo, it)) {
                return false
            }
        }
        return true
    }

    private fun hasCachedChunk(sampleInfo: SampleInfo, chunkIndex: Int): Boolean {
        repeat(sampleInfo.channels) { channelIndex ->
            if (!hasCachedWaveform(sampleInfo, channelIndex, chunkIndex)) return false
        }

        if (sampleInfo.hasSpectrogram) {
            if (!hasCachedSpectrogram(sampleInfo, chunkIndex)) return false
        }

        if (sampleInfo.hasPower) {
            repeat(sampleInfo.powerChannels) { channelIndex ->
                if (!hasCachedPowerGraph(sampleInfo, channelIndex, chunkIndex)) return false
            }
        }

        if (sampleInfo.hasFundamental) {
            if (!hasCachedFundamentalGraph(sampleInfo, chunkIndex)) return false
        }

        return true
    }

    private fun hasCachedWaveform(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
    ): Boolean {
        val targetFile = ChartRepository.getWaveformImageFile(sampleInfo, channelIndex, chunkIndex)
        if (targetFile.exists()) {
            if (targetFile.lastModified() > sampleInfo.lastModified) {
                return true
            }
        }
        return false
    }

    private fun deleteCachedWaveform(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
    ) {
        val targetFile = ChartRepository.getWaveformImageFile(sampleInfo, channelIndex, chunkIndex)
        if (targetFile.exists()) {
            Log.debug("Deleting outdated cache: ${targetFile.absolutePath}")
            targetFile.delete()
        }
    }

    private suspend fun renderWaveform(
        sampleInfo: SampleInfo,
        chunk: SampleChunk?,
        channelIndex: Int,
        chunkIndex: Int,
        appConf: AppConf,
        density: Density,
        layoutDirection: LayoutDirection,
        onRenderProgress: suspend () -> Unit,
    ) {
        if (hasCachedWaveform(sampleInfo, channelIndex, chunkIndex)) {
            waveformStatusList[channelIndex to chunkIndex] = ChartLoadingStatus.Loaded
            onRenderProgress()
            return
        } else {
            deleteCachedWaveform(sampleInfo, channelIndex, chunkIndex)
        }
        requireNotNull(chunk) {
            "Chunk $chunkIndex is required. However it's not loaded."
        }
        val data = chunk.wave.channels[channelIndex].data
        val dataDensity = maxOf(1, appConf.painter.amplitude.unitSize)
        val width = maxOf(1, data.size / dataDensity)
        val maxRawY = 2.0.pow(NORMALIZED_SAMPLE_SIZE_IN_BITS - 1).toFloat()
        val height = maxOf(1, appConf.painter.amplitude.intensityAccuracy)
        val size = Size(width.toFloat(), height.toFloat())
        val newBitmap = ImageBitmap(width, height)
        val color = appConf.painter.amplitude.color.toColorOrNull() ?: AppConf.Amplitude.DEFAULT_COLOR.toColor()
        CanvasDrawScope().draw(density, layoutDirection, Canvas(newBitmap), size) {
            val yScale = maxRawY / height * 2 * (1 + appConf.painter.amplitude.yAxisBlankRate)
            val halfHeight = height / 2f
            val invYScale = 1f / yScale
            val totalLen = data.size
            val chunkCount = if (totalLen == 0) 0 else (totalLen + dataDensity - 1) / dataDensity
            for (index in 0 until chunkCount) {
                val start = index * dataDensity
                val end = minOf(start + dataDensity, totalLen)
                var maxY = Float.NEGATIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY
                for (i in start until end) {
                    val y = halfHeight - data[i] * invYScale
                    if (y > maxY) maxY = y
                    if (y < minY) minY = y
                }
                if (maxY >= minY) {
                    drawRect(
                        color = color,
                        topLeft = Offset(index.toFloat(), minY),
                        size = Size(1f, maxY - minY),
                    )
                }
            }
        }
        yield()
        ChartRepository.putWaveform(sampleInfo, channelIndex, chunkIndex, newBitmap)
        yield()
        waveformStatusList[channelIndex to chunkIndex] = ChartLoadingStatus.Loaded
        onRenderProgress()
    }

    private fun hasCachedSpectrogram(
        sampleInfo: SampleInfo,
        chunkIndex: Int,
    ): Boolean {
        val targetFile = ChartRepository.getSpectrogramImageFile(sampleInfo, chunkIndex)
        if (targetFile.exists()) {
            if (targetFile.lastModified() > sampleInfo.lastModified) {
                return true
            }
        }
        return false
    }

    private fun deleteCachedSpectrogram(
        sampleInfo: SampleInfo,
        chunkIndex: Int,
    ) {
        val targetFile = ChartRepository.getSpectrogramImageFile(sampleInfo, chunkIndex)
        if (targetFile.exists()) {
            Log.debug("Deleting outdated cache: ${targetFile.absolutePath}")
            targetFile.delete()
        }
    }

    private suspend fun renderSpectrogram(
        sampleInfo: SampleInfo,
        chunk: SampleChunk?,
        chunkIndex: Int,
        appConf: AppConf,
        colorPalette: ColorPalette,
        onRenderProgress: suspend () -> Unit,
    ) {
        if (hasCachedSpectrogram(sampleInfo, chunkIndex)) {
            spectrogramStatusList[chunkIndex] = ChartLoadingStatus.Loaded
            onRenderProgress()
            return
        } else {
            deleteCachedSpectrogram(sampleInfo, chunkIndex)
        }
        requireNotNull(chunk) {
            "Chunk $chunkIndex is required. However it's not loaded."
        }
        val rawData = requireNotNull(chunk.spectrogram).data
        if (rawData.isEmpty()) {
            spectrogramStatusList[chunkIndex] = ChartLoadingStatus.Loaded
            onRenderProgress()
            return
        }
        val pointDensity = maxOf(1, appConf.painter.spectrogram.pointDensity)
        val groupCount = (rawData.size + pointDensity - 1) / pointDensity
        var maxYLength = 0
        val data = Array(groupCount) { groupIdx ->
            val start = groupIdx * pointDensity
            val end = minOf(start + pointDensity, rawData.size)
            val count = end - start
            val colLen = rawData[start].size
            if (colLen > maxYLength) maxYLength = colLen
            val result = DoubleArray(colLen)
            for (g in start until end) {
                val point = rawData[g]
                val limit = minOf(colLen, point.size)
                for (i in 0 until limit) {
                    result[i] += point[i]
                }
            }
            val invCount = 1.0 / count
            for (i in 0 until colLen) {
                result[i] *= invCount
            }
            result
        }
        val maxFrequency = maxOf(1f, sampleInfo.sampleRate / 2f)
        val maxDisplayFrequency = appConf.painter.spectrogram.maxFrequency
        val maxMel = MelScale.toMel(maxDisplayFrequency.toDouble()).toInt()
        val step = maxOf(1, appConf.painter.spectrogram.melScaleStep)
        val melCount = (maxMel / step) + 2
        val displayIndexes = DoubleArray(melCount) { idx ->
            val mel = if (idx < melCount - 1) idx * step else maxMel
            val freq = MelScale.toFreq(mel.toDouble())
            freq * maxOf(0, maxYLength - 1) / maxFrequency
        }
        // image size
        val width = maxOf(1, data.size)
        val height = maxOf(1, displayIndexes.size)
        val imageData = ByteArray(width * height * 4)
        val useAlphaPremultiply = appConf.painter.spectrogram.useHighAlphaContrast
        for (xIndex in data.indices) {
            val yArray = data[xIndex]
            if (yArray.isEmpty()) continue
            val ySize = yArray.size
            for (index in 0 until height) {
                val displayIdx = displayIndexes[index]
                val leftIndex = displayIdx.toInt()
                val rightWeight = displayIdx - leftIndex.toDouble()
                val left = if (leftIndex in 0 until ySize) yArray[leftIndex] else 0.0
                val right = if (leftIndex + 1 in 0 until ySize) yArray[leftIndex + 1] else 0.0
                val intensity = left * (1.0 - rightWeight) + right * rightWeight
                val color = colorPalette.get(intensity.toFloat())
                val top = height - 1 - index
                val offset = (top * width + xIndex) * 4
                val alphaPremultiply = if (useAlphaPremultiply) color.alpha else 1f
                imageData[offset] = (color.blue * alphaPremultiply * 255).toInt().toByte()
                imageData[offset + 1] = (color.green * alphaPremultiply * 255).toInt().toByte()
                imageData[offset + 2] = (color.red * alphaPremultiply * 255).toInt().toByte()
                imageData[offset + 3] = (color.alpha * 255).toInt().toByte()
            }
        }
        val imageInfo = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        val bitmap = Image.makeRaster(imageInfo, imageData, width * 4).use { skiaImage ->
            Bitmap.makeFromImage(skiaImage).asComposeImageBitmap()
        }
        yield()
        ChartRepository.putSpectrogram(sampleInfo, chunkIndex, bitmap)
        yield()
        spectrogramStatusList[chunkIndex] = ChartLoadingStatus.Loaded
        onRenderProgress()
    }

    private fun hasCachedPowerGraph(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
    ): Boolean {
        val targetFile = ChartRepository.getPowerGraphImageFile(sampleInfo, channelIndex, chunkIndex)
        if (targetFile.exists()) {
            if (targetFile.lastModified() > sampleInfo.lastModified) {
                return true
            }
        }
        return false
    }

    private fun deleteCachedPowerGraph(
        sampleInfo: SampleInfo,
        channelIndex: Int,
        chunkIndex: Int,
    ) {
        val targetFile = ChartRepository.getPowerGraphImageFile(sampleInfo, channelIndex, chunkIndex)
        if (targetFile.exists()) {
            Log.debug("Deleting outdated cache: ${targetFile.absolutePath}")
            targetFile.delete()
        }
    }

    private suspend fun renderPowerGraph(
        sampleInfo: SampleInfo,
        chunk: SampleChunk?,
        channelIndex: Int,
        chunkIndex: Int,
        appConf: AppConf,
        onRenderProgress: suspend () -> Unit,
    ) {
        if (hasCachedPowerGraph(sampleInfo, channelIndex, chunkIndex)) {
            powerGraphStatusList[channelIndex to chunkIndex] = ChartLoadingStatus.Loaded
            onRenderProgress()
            return
        } else {
            deleteCachedPowerGraph(sampleInfo, channelIndex, chunkIndex)
        }
        requireNotNull(chunk) {
            "Chunk $chunkIndex is required. However it's not loaded."
        }
        // get data
        val data = requireNotNull(chunk.power).data[channelIndex]
        val minValue = appConf.painter.power.minPower
        val maxValue = appConf.painter.power.maxPower
        val range = maxOf(1e-6f, maxValue - minValue)
        // image size
        val width = maxOf(1, data.size)
        val height = maxOf(1, appConf.painter.power.intensityAccuracy)
        val imageData = ByteArray(width * height * 4)
        // draw
        val color = appConf.painter.power.color.toColorOrNull() ?: AppConf.Power.DEFAULT_COLOR.toColor()
        val yArray = IntArray(data.size) { idx ->
            val valueInRange = data[idx].coerceIn(minValue, maxValue)
            (height - 1 - (valueInRange - minValue) / range * (height - 1))
                .roundToInt()
                .coerceIn(0, height - 1)
        }
        val b = (color.blue * 255).toInt().toByte()
        val g = (color.green * 255).toInt().toByte()
        val r = (color.red * 255).toInt().toByte()
        val a = (color.alpha * 255).toInt().toByte()
        for (index in yArray.indices) {
            val y = yArray[index]
            val before = if (index == 0) y else (yArray[index - 1] + y) / 2
            val after = if (index == yArray.lastIndex) y else (yArray[index + 1] + y) / 2
            val start = minOf(before, after).coerceIn(0, height - 1)
            val end = maxOf(before, after).coerceIn(0, height - 1)
            for (i in start..end) {
                val offset = (i * width + index) * 4
                imageData[offset] = b
                imageData[offset + 1] = g
                imageData[offset + 2] = r
                imageData[offset + 3] = a
            }
        }
        val imageInfo = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        val bitmap = Image.makeRaster(imageInfo, imageData, width * 4).use { skiaImage ->
            Bitmap.makeFromImage(skiaImage).asComposeImageBitmap()
        }
        yield()
        ChartRepository.putPowerGraph(sampleInfo, channelIndex, chunkIndex, bitmap)
        yield()
        powerGraphStatusList[channelIndex to chunkIndex] = ChartLoadingStatus.Loaded
        onRenderProgress()
    }

    private fun hasCachedFundamentalGraph(
        sampleInfo: SampleInfo,
        chunkIndex: Int,
    ): Boolean {
        val targetFile = ChartRepository.getFundamentalGraphImageFile(sampleInfo, chunkIndex)
        if (targetFile.exists()) {
            if (targetFile.lastModified() > sampleInfo.lastModified) {
                return true
            }
        }
        return false
    }

    private fun deleteCachedFundamentalGraph(
        sampleInfo: SampleInfo,
        chunkIndex: Int,
    ) {
        val targetFile = ChartRepository.getFundamentalGraphImageFile(sampleInfo, chunkIndex)
        if (targetFile.exists()) {
            targetFile.delete()
        }
    }

    private suspend fun renderFundamentalGraph(
        sampleInfo: SampleInfo,
        chunk: SampleChunk?,
        chunkIndex: Int,
        appConf: AppConf,
        onRenderProgress: suspend () -> Unit,
    ) {
        if (hasCachedFundamentalGraph(sampleInfo, chunkIndex)) {
            fundamentalGraphStatusList[chunkIndex] = ChartLoadingStatus.Loaded
            onRenderProgress()
            return
        } else {
            deleteCachedFundamentalGraph(sampleInfo, chunkIndex)
        }
        requireNotNull(chunk) {
            "Chunk $chunkIndex is required. However it's not loaded."
        }
        // get fundamental data
        val freqData = requireNotNull(chunk.fundamental).freq
        val minDisplaySemitone = Semitone.fromFrequency(appConf.painter.fundamental.minFundamental)
        val maxDisplaySemitone = Semitone.fromFrequency(appConf.painter.fundamental.maxFundamental)
        // get corr data
        val corrData = requireNotNull(chunk.fundamental).corr
        val minDisplayCorr = appConf.painter.fundamental.minDisplayCorr
        val maxDisplayCorr = appConf.painter.fundamental.maxDisplayCorr
        // image size
        val width = maxOf(freqData.size, 1)
        val semitoneSpan = maxOf(1e-6f, maxDisplaySemitone - minDisplaySemitone)
        val corrSpan = maxOf(1e-6f, maxDisplayCorr - minDisplayCorr)
        val height = maxOf(
            1,
            round(
                semitoneSpan *
                    appConf.painter.fundamental.semitoneResolution,
            ).toInt(),
        )
        val imageData = ByteArray(width * height * 4)
        // function to convert frequency to y index
        val semitoneToYIndex: (Float) -> Int = { semitone ->
            val safeSemitone = if (semitone.isNaN()) minDisplaySemitone else semitone
            val valueInRange = safeSemitone.coerceIn(minDisplaySemitone, maxDisplaySemitone)
            val relativeValue = (valueInRange - minDisplaySemitone) / semitoneSpan
            (height - 1 - relativeValue * (height - 1)).roundToInt().coerceIn(0, height - 1)
        }
        // draw reference lines
        if (appConf.painter.fundamental.drawReferenceLine) {
            // get reference frequencies between minDisplayFreq and maxDisplayFreq
            val startCSemitone = (floor(minDisplaySemitone) / 12).toInt()
            val endCSemitone = (floor(maxDisplaySemitone) / 12 + 1).toInt()
            val refSemitoneList = mutableListOf<Float>()
            for (i in startCSemitone until endCSemitone) {
                if (minDisplaySemitone <= i * 12 && i * 12 <= maxDisplaySemitone) {
                    refSemitoneList.add((i * 12).toFloat())
                }
            }
            // draw reference lines
            val refColor = appConf.painter.fundamental.referenceLineColor.toColorOrNull()
                ?: AppConf.Fundamental.DEFAULT_REFERENCE_LINE_COLOR.toColor()
            val refB = (refColor.blue * 255).toInt().toByte()
            val refG = (refColor.green * 255).toInt().toByte()
            val refR = (refColor.red * 255).toInt().toByte()
            val refA = (refColor.alpha * 255).toInt().toByte()
            refSemitoneList.forEach { semitone ->
                val y = semitoneToYIndex(semitone)
                for (x in 0 until width) {
                    val offset = (y * width + x) * 4
                    imageData[offset] = refB
                    imageData[offset + 1] = refG
                    imageData[offset + 2] = refR
                    imageData[offset + 3] = refA
                }
            }
        }
        // draw fundamental graph
        val color = appConf.painter.fundamental.color.toColorOrNull() ?: AppConf.Fundamental.DEFAULT_COLOR.toColor()
        val yArray = IntArray(freqData.size) { idx -> semitoneToYIndex(Semitone.fromFrequency(freqData[idx])) }
        for (index in yArray.indices) {
            val y = yArray[index]
            // calculate start and end of the line
            val before = if (index == 0) y else (yArray[index - 1] + y) / 2
            val after = if (index == yArray.lastIndex) y else (yArray[index + 1] + y) / 2
            val start = minOf(before, after).coerceIn(0, height - 1)
            val end = maxOf(before, after).coerceIn(0, height - 1)
            // calculate intensity
            val corr = corrData.getOrElse(index) { 0f }
            val relaCorr = (corr - minDisplayCorr) / corrSpan
            val intensity = maxOf(0f, minOf(255f, relaCorr * 255f))
            // draw line
            if (intensity > 0) {
                val b = (color.blue * intensity).toInt().toByte()
                val g = (color.green * intensity).toInt().toByte()
                val r = (color.red * intensity).toInt().toByte()
                val a = (color.alpha * intensity).toInt().toByte()
                for (i in start..end) {
                    val offset = (i * width + index) * 4
                    imageData[offset] = b
                    imageData[offset + 1] = g
                    imageData[offset + 2] = r
                    imageData[offset + 3] = a
                }
            }
        }
        val imageInfo = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        val bitmap = Image.makeRaster(imageInfo, imageData, width * 4).use { skiaImage ->
            Bitmap.makeFromImage(skiaImage).asComposeImageBitmap()
        }
        yield()
        ChartRepository.putFundamentalGraph(sampleInfo, chunkIndex, bitmap)
        yield()
        fundamentalGraphStatusList[chunkIndex] = ChartLoadingStatus.Loaded
        onRenderProgress()
    }

    companion object {
        private const val PAINTING_ALGORITHM_VERSION = 7
    }
}
