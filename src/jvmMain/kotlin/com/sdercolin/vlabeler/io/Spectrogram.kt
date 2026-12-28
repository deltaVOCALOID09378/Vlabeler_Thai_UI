package com.sdercolin.vlabeler.io

import androidx.compose.runtime.Immutable
import com.github.psambit9791.jdsp.transform.FastFourier
import com.github.psambit9791.jdsp.windows.Bartlett
import com.github.psambit9791.jdsp.windows.Blackman
import com.github.psambit9791.jdsp.windows.BlackmanHarris
import com.github.psambit9791.jdsp.windows.Hamming
import com.github.psambit9791.jdsp.windows.Hanning
import com.github.psambit9791.jdsp.windows.Rectangular
import com.github.psambit9791.jdsp.windows.Triangular
import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.model.AppConf
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Data class to represent a spectrogram.
 *
 * @param data A list of frequency data. Each element is a frequency data of a time frame.
 * @param hopSize The hop size of the spectrogram.
 */
@Immutable
data class Spectrogram(val data: List<DoubleArray>, val hopSize: Int)

private const val STANDARD_SAMPLE_RATE = 44100

/**
 * Convert a wave to a spectrogram.
 */
fun Wave.toSpectrogram(conf: AppConf.Spectrogram, sampleRate: Float): Spectrogram {
    val dataLength = channels.minOfOrNull { it.data.size } ?: 0
    val channelCount = channels.size
    if (dataLength == 0 || channelCount == 0 || sampleRate <= 0f) {
        return Spectrogram(listOf(), 1)
    }
    val maxFrequencyRate = conf.maxFrequency / sampleRate * 2
    val hopSize = maxOf(1, (conf.standardHopSize * sampleRate / STANDARD_SAMPLE_RATE).roundToInt())
    val windowSize = maxOf(
        2,
        (conf.standardWindowSize * 2.0.pow(sampleRate.toDouble() / STANDARD_SAMPLE_RATE)).toInt(),
    )

    val min = conf.minIntensity.toDouble()
    val max = conf.maxIntensity.toDouble()
    runCatching { require(min < max) { "minIntensity must be less than maxIntensity" } }
        .onFailure {
            Log.error(it)
            return Spectrogram(listOf(), hopSize)
        }

    val window = when (conf.windowType) {
        AppConf.WindowType.Hamming -> Hamming(windowSize).window
        AppConf.WindowType.Hanning -> Hanning(windowSize).window
        AppConf.WindowType.Rectangular -> Rectangular(windowSize).window
        AppConf.WindowType.Triangular -> Triangular(windowSize).window
        AppConf.WindowType.Blackman -> Blackman(windowSize).window
        AppConf.WindowType.BlackmanHarris -> BlackmanHarris(windowSize).window
        AppConf.WindowType.Bartlett -> Bartlett(windowSize).window
    }

    val halfWindow = windowSize / 2
    val paddedLength = dataLength + halfWindow * 2
    if (paddedLength < windowSize) return Spectrogram(listOf(), hopSize)

    val paddedData = DoubleArray(paddedLength)
    if (channelCount == 1) {
        val ch0 = channels[0].data
        for (i in 0 until dataLength) {
            paddedData[halfWindow + i] = ch0[i].toDouble()
        }
    } else {
        val invChannels = 1.0 / channelCount
        for (i in 0 until dataLength) {
            var sum = 0.0
            for (c in 0 until channelCount) {
                sum += channels[c].data[i].toDouble()
            }
            paddedData[halfWindow + i] = sum * invChannels
        }
    }

    val frameCount = (paddedLength - windowSize) / hopSize + 1
    if (frameCount <= 0) return Spectrogram(listOf(), hopSize)

    val invRange = 1.0 / (max - min)
    val invWindowSize = 1.0 / windowSize
    val output = ArrayList<DoubleArray>(frameCount)
    val signal = DoubleArray(windowSize)

    for (frameIndex in 0 until frameCount) {
        val start = frameIndex * hopSize
        for (j in 0 until windowSize) {
            signal[j] = paddedData[start + j] * window[j]
        }
        val fft = FastFourier(signal)
        fft.transform()
        val magnitude = fft.getMagnitude(true)
        val frequencySize = maxOf(0, (magnitude.size * maxFrequencyRate).toInt())
        val normalized = DoubleArray(frequencySize)
        val validLimit = minOf(frequencySize, magnitude.size)
        for (j in 0 until validLimit) {
            val db = 20.0 * log10(magnitude[j] * invWindowSize)
            normalized[j] = (db.coerceIn(min, max) - min) * invRange
        }
        output.add(normalized)
    }

    return Spectrogram(output, hopSize)
}

/**
 * Convert a frequency to a mel scale or a mel to a frequency.
 */
object MelScale {
    fun toMel(frequency: Double): Double {
        return 2595 * log10(1 + frequency / 700)
    }

    fun toFreq(mel: Double): Double {
        return (10.0.pow(mel / 2595) - 1) * 700
    }
}
