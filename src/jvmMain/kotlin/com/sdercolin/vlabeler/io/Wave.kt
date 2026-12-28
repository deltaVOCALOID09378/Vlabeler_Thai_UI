package com.sdercolin.vlabeler.io

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.model.AppConf
import com.sdercolin.vlabeler.model.Project
import com.sdercolin.vlabeler.model.SampleChunk
import com.sdercolin.vlabeler.model.SampleInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.sound.sampled.AudioSystem

/**
 * Data class to represent a wave.
 *
 * @property channels A list of channels. Each channel is a list of amplitude data.
 */
@Immutable
class Wave(val channels: List<Channel>) {
    @Stable
    class Channel(val data: FloatArray)

    val length get() = channels[0].data.size
}

/**
 * Load a sample chunk from a sample file.
 *
 * @param project The project.
 * @param sampleInfo The sample info.
 * @param appConf The app configuration.
 * @param chunkIndex The index of the chunk to load.
 * @param chunkSize The number of frames in each chunk. The last chunk may have fewer frames, but it doesn't matter
 *     because the chunkSize is used for calculating the offset of the current chunk.
 */
suspend fun loadSampleChunk(
    project: Project,
    sampleInfo: SampleInfo,
    appConf: AppConf,
    chunkIndex: Int,
    chunkSize: Int,
): Result<SampleChunk> = withContext(Dispatchers.IO) {
    runCatching {
        val rawStream = AudioSystem.getAudioInputStream(sampleInfo.getFile(project))
        val wave = rawStream.use { source ->
            val format = source.format.normalize(appConf.painter.amplitude.resampleDownToHz)
            AudioSystem.getAudioInputStream(format, source).use { stream ->
                val offset = chunkIndex * chunkSize.toLong()
                val sampleByteSize = stream.format.sampleSizeInBits / 8
                val channelCount = sampleInfo.channels
                val frameSize = sampleByteSize * channelCount
                val isBigEndian = stream.format.isBigEndian
                val buffer = ByteArray(chunkSize * frameSize)
                var remainingSkip = offset * frameSize
                while (remainingSkip > 0L) {
                    val skipped = stream.skip(remainingSkip)
                    if (skipped <= 0L) break
                    remainingSkip -= skipped
                }
                Log.debug("Loading chunk $chunkIndex: offset=$offset")
                val readSize = stream.readNBytes(buffer, 0, chunkSize * frameSize)
                val readFrameCount = readSize / frameSize
                val channelArrays = Array(channelCount) { FloatArray(readFrameCount) }
                val normalizeRatio = sampleInfo.normalizeRatio
                for (frameIndex in 0 until readFrameCount) {
                    val frameStart = frameIndex * frameSize
                    for (channelIndex in 0 until channelCount) {
                        val sample = getSampleValueFromBuffer(
                            buffer = buffer,
                            offset = frameStart + channelIndex * sampleByteSize,
                            sampleByteSize = sampleByteSize,
                            isBigEndian = isBigEndian,
                        )
                        channelArrays[channelIndex][frameIndex] = if (normalizeRatio != null) {
                            sample * normalizeRatio
                        } else {
                            sample
                        }
                    }
                }
                Wave(channels = channelArrays.map { Wave.Channel(it) })
            }
        }
        val spectrogram = if (appConf.painter.spectrogram.enabled) {
            wave.toSpectrogram(appConf.painter.spectrogram, sampleInfo.sampleRate)
        } else null
        val power = if (appConf.painter.power.enabled) {
            wave.toPower(appConf.painter.power)
        } else null
        val fundamental = if (appConf.painter.fundamental.enabled) {
            wave.toFundamental(appConf.painter.fundamental, sampleInfo.sampleRate)
        } else null
        SampleChunk(
            info = sampleInfo,
            index = chunkIndex,
            wave = wave,
            spectrogram = spectrogram,
            power = power,
            fundamental = fundamental,
        )
    }.onFailure {
        if (it is CancellationException) {
            Log.info("Cancelled loading chunk $chunkIndex")
        } else {
            Log.error("Error loading chunk $chunkIndex")
            Log.error(it)
        }
    }
}

/**
 * Decode a signed PCM sample value directly from [buffer] without intermediate allocations.
 */
fun getSampleValueFromBuffer(
    buffer: ByteArray,
    offset: Int,
    sampleByteSize: Int,
    isBigEndian: Boolean,
): Float {
    var value = 0
    if (isBigEndian) {
        for (i in 0 until sampleByteSize) {
            val byte = buffer[offset + i].toInt()
            val part = if (i == 0) byte else (byte and 0xFF)
            value = value or (part shl (8 * (sampleByteSize - 1 - i)))
        }
    } else {
        for (i in 0 until sampleByteSize) {
            val byte = buffer[offset + i].toInt()
            val part = if (i == sampleByteSize - 1) byte else (byte and 0xFF)
            value = value or (part shl (8 * i))
        }
    }
    return value.toFloat()
}

/**
 * Get the amplitude value of a sample from the given frame. By "sample", we mean the value of a single channel in a
 * frame.
 *
 * @param frame The data of the frame.
 * @param frameSize The size of a frame in bytes. This should be equal to [frame].size.
 * @param channelIndex The index of the channel.
 * @param channelCount The number of channels.
 * @param isBigEndian Whether the data is big endian.
 */
fun getSampleValueFromFrame(
    frame: ByteArray,
    frameSize: Int,
    channelIndex: Int,
    channelCount: Int,
    isBigEndian: Boolean,
): Float {
    val sampleSize = frameSize / channelCount
    return getSampleValueFromBuffer(
        buffer = frame,
        offset = channelIndex * sampleSize,
        sampleByteSize = sampleSize,
        isBigEndian = isBigEndian,
    )
}

const val WAVE_LOADING_ALGORITHM_VERSION = 4
