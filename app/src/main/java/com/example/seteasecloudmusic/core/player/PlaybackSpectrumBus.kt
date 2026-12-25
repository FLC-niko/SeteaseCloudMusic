package com.example.seteasecloudmusic.core.player

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10

/**
 * 归一化平滑后的播放输出三频段能量（低/中/高频及缩放能量），
 * 直接采自 Media3 PCM 音频管线，无需麦克风权限。
 */
data class PlaybackSpectrum(
    val low: Float,
    val mid: Float,
    val high: Float,
    val zoomEnergy: Float = low * 0.9f + mid * 0.1f
) {
    companion object {
        val Zero = PlaybackSpectrum(0f, 0f, 0f, 0f)
    }
}

/**
 * 频谱包络平滑器（参考 MeiloX `SpectrumEnvelope`）：
 * 在 UI 渲染帧率上运行，把对数分贝换算、4 帧加权历史与峰值衰减移出音频渲染线程。
 */
internal class SpectrumEnvelope {
    private val history = FloatArray(12)
    private val peaks = FloatArray(3)
    private val current = FloatArray(3)
    private val decayRates = floatArrayOf(ln(0.98f) * 120f, ln(0.99f) * 120f, ln(0.999f) * 120f)
    private val zoomHistory = FloatArray(8)
    private val zoomPeaks = FloatArray(2)
    private val zoomLevels = FloatArray(2)
    private val zoomDecayRates = floatArrayOf(ln(0.98f) * 60f, ln(0.99f) * 60f)
    private var index = 0

    fun update(power: FloatArray, seconds: Float, zoomIntensity: Float = 1f): PlaybackSpectrum {
        val dt = seconds.coerceIn(0f, 0.25f)
        val retention = exp(-83.17766f * dt)
        val zoomRetention = exp(-41.58883f * dt)
        for (band in 0..2) {
            val level = levelFor(power[band])
            val drivesZoom = band < zoomLevels.size
            history[index * 3 + band] = smootherstep(level)
            if (drivesZoom) zoomHistory[index * 2 + band] = level * zoomIntensity
            var weighted = 0f
            var weightedZoom = 0f
            for (age in 0..3) {
                val report = (index + 1 + age) % 4
                val weight = (age + 1) * 0.1f
                weighted += history[report * 3 + band] * weight
                if (drivesZoom) weightedZoom += zoomHistory[report * 2 + band] * weight
            }
            peaks[band] = maxOf(peaks[band] * exp(decayRates[band] * dt), weighted)
            current[band] = peaks[band] + (current[band] - peaks[band]) * retention
            if (current[band] < 0.0001f) current[band] = 0f
            if (drivesZoom) {
                zoomPeaks[band] = maxOf(zoomPeaks[band] * exp(zoomDecayRates[band] * dt), weightedZoom)
                zoomLevels[band] = zoomPeaks[band] + (zoomLevels[band] - zoomPeaks[band]) * zoomRetention
            }
        }
        index = (index + 1) % 4
        val zoomEnergy = smootherstep(zoomLevels[0].coerceIn(0f, 1f)) * 0.9f +
            smootherstep(zoomLevels[1].coerceIn(0f, 1f)) * 0.1f
        return PlaybackSpectrum(current[0], current[1], current[2], zoomEnergy)
    }

    fun reset() {
        history.fill(0f)
        peaks.fill(0f)
        current.fill(0f)
        zoomHistory.fill(0f)
        zoomPeaks.fill(0f)
        zoomLevels.fill(0f)
        index = 0
    }

    private fun levelFor(energy: Float): Float = if (energy.isFinite() && energy > 0f) {
        ((10f * log10(energy) + 55f) / 47f).coerceIn(0f, 1f)
    } else 0f

    private fun smootherstep(level: Float): Float {
        val x = level.coerceIn(0f, 1f)
        return x * x * x * (x * (x * 6f - 15f) + 10f)
    }
}

/**
 * 零堆分配只读三频段 PCM 能量分析器（参考 MeiloX `PcmSpectrumAnalyzer`）：
 * 采用 1 阶 IIR 分频（30Hz 高通去直流、300Hz 低通取低频鼓点、3500Hz 中通分中/高频），
 * 每约 20ms 窗口输出一次非相消立体声功率快照。
 */
internal class PcmSpectrumAnalyzer(
    private val sampleRate: Int,
    private val channelCount: Int,
    private val encoding: Int
) {
    private val bytesPerSample = bytesPerSample(encoding)

    init {
        require(sampleRate > 0 && channelCount > 0 && bytesPerSample > 0)
    }

    val bytesPerFrame = bytesPerSample * channelCount
    private val highPassDecay = exp(-2.0 * PI * 30.0 / sampleRate).toFloat()
    private val lowPassBlend = (1.0 - exp(-2.0 * PI * minOf(300.0, sampleRate * 0.45) / sampleRate)).toFloat()
    private val midPassBlend = (1.0 - exp(-2.0 * PI * minOf(3_500.0, sampleRate * 0.45) / sampleRate)).toFloat()
    private val previousInput = FloatArray(channelCount)
    private val highPass = FloatArray(channelCount)
    private val lowPass = FloatArray(channelCount)
    private val midPass = FloatArray(channelCount)
    private val windowFrames = (sampleRate / 50).coerceAtLeast(1)
    private var windowSize = 0
    private val windowPower = DoubleArray(3)

    /** 只读遍历 [start, end) 范围内的 PCM 帧，不修改缓冲区位置与数据；每满一个窗口通过 [onWindow] 产出功率。 */
    fun consume(
        buffer: ByteBuffer,
        start: Int,
        end: Int,
        onWindow: (low: Float, mid: Float, high: Float) -> Unit
    ) {
        var offset = start
        while (offset + bytesPerFrame <= end) {
            var lowPower = 0f
            var midPower = 0f
            var highPower = 0f
            for (channel in 0 until channelCount) {
                val input = readSample(buffer, offset)
                offset += bytesPerSample
                val high = highPassDecay * (highPass[channel] + input - previousInput[channel])
                previousInput[channel] = input
                highPass[channel] = high
                lowPass[channel] += lowPassBlend * (high - lowPass[channel])
                midPass[channel] += midPassBlend * (high - midPass[channel])
                val low = lowPass[channel]
                val mid = midPass[channel] - low
                val treble = high - midPass[channel]
                lowPower += low * low
                midPower += mid * mid
                highPower += treble * treble
            }
            windowPower[0] += lowPower
            windowPower[1] += midPower
            windowPower[2] += highPower
            if (++windowSize == windowFrames) {
                val divisor = windowSize.toDouble() * channelCount
                onWindow(
                    (windowPower[0] / divisor).toFloat(),
                    (windowPower[1] / divisor).toFloat(),
                    (windowPower[2] / divisor).toFloat()
                )
                windowPower.fill(0.0)
                windowSize = 0
            }
        }
    }

    fun reset() {
        previousInput.fill(0f)
        highPass.fill(0f)
        lowPass.fill(0f)
        midPass.fill(0f)
        windowSize = 0
        windowPower.fill(0.0)
    }

    private fun readSample(buffer: ByteBuffer, offset: Int): Float = when (encoding) {
        C.ENCODING_PCM_8BIT -> ((buffer.get(offset).toInt() and 0xFF) - 128) / 128f
        C.ENCODING_PCM_16BIT -> buffer.getShort(offset) / 32768f
        C.ENCODING_PCM_24BIT -> (
            (buffer.get(offset).toInt() and 0xFF) or
                ((buffer.get(offset + 1).toInt() and 0xFF) shl 8) or
                (buffer.get(offset + 2).toInt() shl 16)
            ) / 8388608f
        C.ENCODING_PCM_32BIT -> buffer.getInt(offset) / 2147483648f
        C.ENCODING_PCM_FLOAT -> buffer.getFloat(offset).let { if (it.isFinite()) it.coerceIn(-1f, 1f) else 0f }
        else -> 0f
    }

    companion object {
        fun bytesPerSample(encoding: Int): Int = when (encoding) {
            C.ENCODING_PCM_8BIT -> 1
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> 0
        }
    }
}

/**
 * 进程内只读 PCM 频谱总线：
 * - [audioProcessor] 挂载至 Media3 `DefaultAudioSink`，透传音频零改动；
 * - 仅在存在活跃订阅者（播放页可见且开启频谱律动开关）时执行 IIR 三频分析，关闭时零 DSP 开销；
 * - 内置 32 槽时间环形缓冲，以 ~110ms 延迟对齐扬声器/耳机实际发声节拍。
 */
@OptIn(UnstableApi::class)
object PlaybackSpectrumBus {
    private const val RING_CAPACITY = 32
    private const val OUTPUT_SYNC_LATENCY_MS = 110L
    private const val STALE_TIMEOUT_MS = 320L

    private val lock = Any()
    private val ringTimesMs = LongArray(RING_CAPACITY)
    private val ringPowers = FloatArray(RING_CAPACITY * 3)
    private var ringHead = 0
    private var ringSize = 0
    private val activeObservers = AtomicInteger(0)

    @Volatile
    private var playbackActive = false

    val audioProcessor: AudioProcessor = SpectrumPassThroughProcessor()

    fun retainObserver() {
        activeObservers.incrementAndGet()
    }

    fun releaseObserver() {
        val remaining = activeObservers.decrementAndGet()
        if (remaining <= 0) {
            activeObservers.set(0)
            clearBuffer()
        }
    }

    fun setPlaybackActive(active: Boolean) {
        playbackActive = active
        if (!active) {
            clearBuffer()
        }
    }

    /**
     * 供 UI 渲染线程按 30fps 采样当前时刻对应的三频段功率；
     * 若未播放或数据已过期，将 [destination] 清零。
     */
    fun samplePower(destination: FloatArray, nowElapsedMs: Long = SystemClock.elapsedRealtime()) {
        if (!playbackActive || activeObservers.get() <= 0) {
            destination.fill(0f)
            return
        }
        val targetMs = nowElapsedMs - OUTPUT_SYNC_LATENCY_MS
        synchronized(lock) {
            if (ringSize == 0) {
                destination.fill(0f)
                return
            }
            var chosenSlot = -1
            var latestSlot = (ringHead + ringSize - 1) % RING_CAPACITY
            for (i in 0 until ringSize) {
                val slot = (ringHead + i) % RING_CAPACITY
                if (ringTimesMs[slot] <= targetMs) {
                    chosenSlot = slot
                } else {
                    break
                }
            }
            val slot = if (chosenSlot >= 0) chosenSlot else latestSlot
            if (nowElapsedMs - ringTimesMs[slot] > STALE_TIMEOUT_MS) {
                destination.fill(0f)
                return
            }
            val base = slot * 3
            destination[0] = ringPowers[base]
            destination[1] = ringPowers[base + 1]
            destination[2] = ringPowers[base + 2]
        }
    }

    private fun pushWindow(timeMs: Long, low: Float, mid: Float, high: Float) {
        synchronized(lock) {
            if (ringSize == RING_CAPACITY) {
                ringHead = (ringHead + 1) % RING_CAPACITY
                ringSize--
            }
            val tail = (ringHead + ringSize) % RING_CAPACITY
            ringTimesMs[tail] = timeMs
            val base = tail * 3
            ringPowers[base] = low
            ringPowers[base + 1] = mid
            ringPowers[base + 2] = high
            ringSize++
        }
    }

    private fun clearBuffer() {
        synchronized(lock) {
            ringHead = 0
            ringSize = 0
            ringPowers.fill(0f)
        }
    }

    private class SpectrumPassThroughProcessor : BaseAudioProcessor() {
        private var analyzer: PcmSpectrumAnalyzer? = null

        override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
            if (
                inputAudioFormat.sampleRate <= 0 ||
                inputAudioFormat.channelCount <= 0 ||
                PcmSpectrumAnalyzer.bytesPerSample(inputAudioFormat.encoding) <= 0
            ) {
                analyzer = null
                return AudioFormat.NOT_SET
            }
            analyzer = PcmSpectrumAnalyzer(
                sampleRate = inputAudioFormat.sampleRate,
                channelCount = inputAudioFormat.channelCount,
                encoding = inputAudioFormat.encoding
            )
            return inputAudioFormat
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val start = inputBuffer.position()
            val end = inputBuffer.limit()
            val remaining = end - start
            if (remaining <= 0) return

            val activeAnalyzer = analyzer
            if (activeAnalyzer != null && activeObservers.get() > 0 && playbackActive) {
                val nowMs = SystemClock.elapsedRealtime()
                activeAnalyzer.consume(inputBuffer, start, end) { low, mid, high ->
                    pushWindow(nowMs, low, mid, high)
                }
            }

            val output = replaceOutputBuffer(remaining)
            output.put(inputBuffer)
            output.flip()
        }

        override fun onFlush() {
            analyzer?.reset()
            clearBuffer()
        }

        override fun onReset() {
            analyzer = null
            clearBuffer()
        }
    }
}
