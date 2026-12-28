package com.sdercolin.vlabeler.model

import androidx.compose.runtime.Immutable
import com.sdercolin.vlabeler.audio.conversion.WaveConverter
import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.io.WAVE_LOADING_ALGORITHM_VERSION
import com.sdercolin.vlabeler.io.getSampleValueFromBuffer
import com.sdercolin.vlabeler.io.normalize
import com.sdercolin.vlabeler.repository.ConvertedAudioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.absoluteValue
import kotlin.math.ceil
import kotlin.math.pow

/**
 * Information of a sample file read at the first time and stored for later use.
 *
 * @property name The name with extension of the sample file.
 * @property file The path of the sample file relative to the project root directory.
 * @property convertedFile The path of the converted sample file relative to the project root directory.
 * @property moduleName The name of the module that the sample file belongs to.
 * @property sampleRate The sample rate of the sample file.
 * @property maxSampleRate The maximum sample rate according to the current configuration.
 * @property normalize Whether to normalize the sample file.
 * @property normalizeRatio The ratio of the normalization.
 * @property channels The number of channels in the sample file.
 * @property length The number of frames in the sample file.
 * @property lengthMillis The length of the sample file in milliseconds.
 * @property chunkSize The number of frames in each chunk. The last chunk may have fewer frames, but it doesn't matter
 *     because the chunkSize is used for calculating the offset of the current chunk.
 * @property chunkCount The number of chunks.
 * @property hasSpectrogram Whether spectrogram is loaded for the sample file.
 * @property hasPower Whether power is loaded for the sample file.
 * @property powerChannels The number of power channels.
 * @property hasFundamental Whether fundamental is loaded for the sample file.
 * @property lastModified The last modified time of the sample file.
 * @property algorithmVersion The version of the algorithm used to load the sample file.
 */
@Serializable
@Immutable
data class SampleInfo(
    val name: String,
    val file: String,
    val convertedFile: String? = null,
    val moduleName: String,
    val sampleRate: Float,
    val maxSampleRate: Int,
    val normalize: Boolean,
    val normalizeRatio: Float?,
    val channels: Int,
    val length: Int,
    val lengthMillis: Float,
    val chunkSize: Int,
    val chunkCount: Int,
    val hasSpectrogram: Boolean,
    val hasPower: Boolean,
    val powerChannels: Int,
    val hasFundamental: Boolean,
    val lastModified: Long,
    val algorithmVersion: Int,
) {

    val totalChartCount: Int
        get() = chunkCount *
            (
                channels + (if (hasSpectrogram) 1 else 0) +
                    (if (hasPower) powerChannels else 0) +
                    (if (hasFundamental) 1 else 0)
                )

    fun getFile(project: Project): File = project.rootSampleDirectory.resolve(convertedFile ?: file)

    fun shouldReload(project: Project, sampleFile: File, appConf: AppConf): Boolean {
        val appMaxSampleRate = appConf.painter.amplitude.resampleDownToHz
        val appNormalize = appConf.painter.amplitude.normalize
        val appHasSpectrogram = appConf.painter.spectrogram.enabled
        val appHasPower = appConf.painter.power.enabled
        val appHasFundamental = appConf.painter.fundamental.enabled
        val correctPowerChannels = if (appConf.painter.power.mergeChannels) {
            powerChannels == 1
        } else {
            powerChannels == channels
        }
        val shouldHaveConvertedFile = WaveConverter.converters.any { it.accept(sampleFile, appConf.painter.conversion) }
        return maxSampleRate != appMaxSampleRate ||
            normalize != appNormalize ||
            hasSpectrogram != appHasSpectrogram ||
            hasPower != appHasPower ||
            !correctPowerChannels ||
            hasFundamental != appHasFundamental ||
            algorithmVersion != WAVE_LOADING_ALGORITHM_VERSION ||
            !getFile(project).exists() ||
            lastModified != sampleFile.lastModified() ||
            ((convertedFile != null) != shouldHaveConvertedFile) ||
            (convertedFile != null && !project.rootSampleDirectory.resolve(convertedFile).exists())
    }

    companion object {

        suspend fun load(project: Project, moduleName: String, file: File, appConf: AppConf): Result<SampleInfo> =
            runCatching {
                val convertedFile = createCachedWavFile(project, moduleName, file, appConf)
                val maxSampleRate = appConf.painter.amplitude.resampleDownToHz
                val normalize = appConf.painter.amplitude.normalize
                val (format, frameLength, normalizeRatio) = AudioSystem.getAudioInputStream(convertedFile ?: file)
                    .use { stream ->
                        if (stream.format.encoding !in arrayOf(
                                AudioFormat.Encoding.PCM_SIGNED,
                                AudioFormat.Encoding.PCM_FLOAT,
                            )
                        ) {
                            throw Exception("Unsupported audio encoding: ${stream.format.encoding}")
                        }
                        val normalizedFormat = stream.format.normalize(maxSampleRate)
                        Log.debug("Sample info loaded: $normalizedFormat")
                        val frameLengthLong =
                            stream.frameLength * normalizedFormat.sampleRate / stream.format.sampleRate
                        if (frameLengthLong > Int.MAX_VALUE) {
                            throw IllegalArgumentException(
                                "Cannot load sample with frame length ($frameLengthLong) > ${Int.MAX_VALUE}",
                            )
                        }
                        var ratio: Float? = null
                        if (normalize) {
                            AudioSystem.getAudioInputStream(normalizedFormat, stream).use { convertedStream ->
                                val peakValue = loadPeakValue(convertedStream)
                                val maxValue = 2.0.pow(normalizedFormat.sampleSizeInBits - 1).toFloat()
                                if (peakValue > 0f) {
                                    ratio = maxValue / peakValue
                                }
                            }
                        }
                        Triple(normalizedFormat, maxOf(1, frameLengthLong.toInt()), ratio)
                    }
                val channelNumber = format.channels
                val powerChannels = if (appConf.painter.power.mergeChannels) 1 else channelNumber

                val maxChunkSize = appConf.painter.maxDataChunkSize
                val sampleRate = format.sampleRate
                val lengthInMillis = frameLength / sampleRate * 1000
                val chunkCount = maxOf(1, ceil(frameLength.toDouble() / maxChunkSize).toInt())
                val chunkSize = maxOf(1, frameLength / chunkCount)

                val filePath = file.relativeTo(project.rootSampleDirectory).path.replace(File.separatorChar, '/')
                val convertedFilePath = convertedFile?.relativeTo(project.rootSampleDirectory)
                    ?.path?.replace(File.separatorChar, '/')

                SampleInfo(
                    name = file.name,
                    file = filePath,
                    convertedFile = convertedFilePath,
                    moduleName = moduleName,
                    sampleRate = sampleRate,
                    maxSampleRate = maxSampleRate,
                    normalize = normalize,
                    normalizeRatio = normalizeRatio,
                    channels = channelNumber,
                    length = frameLength,
                    lengthMillis = lengthInMillis,
                    chunkSize = chunkSize,
                    chunkCount = chunkCount,
                    hasSpectrogram = appConf.painter.spectrogram.enabled,
                    hasPower = appConf.painter.power.enabled,
                    powerChannels = powerChannels,
                    hasFundamental = appConf.painter.fundamental.enabled,
                    lastModified = file.lastModified(),
                    algorithmVersion = WAVE_LOADING_ALGORITHM_VERSION,
                )
            }

        private suspend fun loadPeakValue(stream: AudioInputStream): Float {
            return withContext(Dispatchers.IO) {
                val format = stream.format
                val sampleByteSize = format.sampleSizeInBits / 8
                val channelCount = format.channels
                val frameSize = sampleByteSize * channelCount
                if (frameSize <= 0) return@withContext 0f
                val isBigEndian = format.isBigEndian
                val framesPerBuffer = maxOf(1, 65536 / frameSize)
                val buffer = ByteArray(framesPerBuffer * frameSize)
                var maxAbsolute = 0f
                while (true) {
                    val readSize = stream.read(buffer, 0, buffer.size)
                    if (readSize <= 0) break
                    val fullFrames = readSize / frameSize
                    for (frameIdx in 0 until fullFrames) {
                        val frameStart = frameIdx * frameSize
                        for (channelIndex in 0 until channelCount) {
                            val sample = getSampleValueFromBuffer(
                                buffer = buffer,
                                offset = frameStart + channelIndex * sampleByteSize,
                                sampleByteSize = sampleByteSize,
                                isBigEndian = isBigEndian,
                            )
                            val absSample = sample.absoluteValue
                            if (absSample > maxAbsolute) {
                                maxAbsolute = absSample
                            }
                        }
                    }
                }
                maxAbsolute
            }
        }

        private suspend fun createCachedWavFile(
            project: Project,
            moduleName: String,
            file: File,
            appConf: AppConf,
        ): File? {
            val converter = WaveConverter.converters.find { it.accept(file, appConf.painter.conversion) } ?: return null
            Log.debug("Converting ${file.name} to wav using ${converter.javaClass.simpleName}")
            return ConvertedAudioRepository.create(project, file, moduleName, converter, appConf)
        }
    }
}
