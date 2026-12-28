package com.sdercolin.vlabeler.io

import androidx.compose.runtime.Immutable
import com.sdercolin.vlabeler.model.AppConf
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Data class to represent a power.
 *
 * @param data A list of power data. Each element is a power data of a channel.
 */
@Immutable
data class Power(val data: List<FloatArray>)

/**
 * Convert a wave to power.
 *
 * @param conf The power configuration.
 */
fun Wave.toPower(conf: AppConf.Power): Power {
    val ref = 2.0.pow(NORMALIZED_SAMPLE_SIZE_IN_BITS - 1).toFloat()
    // merge channels
    val merged = if (conf.mergeChannels) {
        val dataLength = channels.minOf { it.data.size }
        val data = Wave.Channel(
            FloatArray(dataLength) { i ->
                channels.sumOf { it.data[i].toDouble() }.toFloat() / channels.size
            },
        )
        listOf(data)
    } else {
        channels
    }
    // calculate power
    val power = merged.map { channel ->
        val raw = channel.data
        val rawLen = raw.size
        val windowSize = maxOf(1, conf.windowSize)
        val unitSize = maxOf(1, conf.unitSize)
        val padding = maxOf(0, (windowSize - unitSize) / 2)
        val totalLen = rawLen + padding
        if (totalLen == 0) return@map FloatArray(0)
        val frameCount = (totalLen + unitSize - 1) / unitSize
        val result = FloatArray(frameCount)
        val invRef = 1.0 / ref
        for (frameIndex in 0 until frameCount) {
            val winStart = frameIndex * unitSize
            val winEnd = minOf(winStart + windowSize, totalLen)
            val count = winEnd - winStart
            var sumSq = 0.0
            val dataStart = maxOf(0, winStart - padding)
            val dataEnd = minOf(rawLen, winEnd - padding)
            for (i in dataStart until dataEnd) {
                val value = raw[i].toDouble()
                sumSq += value * value
            }
            val rms = sqrt(sumSq / count)
            result[frameIndex] = (20.0 * log10(maxOf(rms, 1.0) * invRef)).toFloat()
        }
        result
    }
    return Power(power)
}
