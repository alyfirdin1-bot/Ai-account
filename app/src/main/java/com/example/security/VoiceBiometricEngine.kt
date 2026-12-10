package com.example.security

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.OwnerVoiceprintProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "VoiceBiometric"

data class VoiceprintSample(
    val featureVector: List<Float>,
    val medianPitchHz: Float,
    val voicedRatio: Float
)

data class VoiceGateDecision(
    val isHumanSpeech: Boolean,
    val isOwnerMatched: Boolean,
    val isNoiseBlocked: Boolean,
    val similarityPercent: Int,
    val pitchHz: Float,
    val rmsLevel: Float,
    val statusBn: String
)

class ProcessedAudioInput(
    val audioRecord: AudioRecord,
    private val echoCanceler: AcousticEchoCanceler?,
    private val noiseSuppressor: NoiseSuppressor?,
    private val gainControl: AutomaticGainControl?
) {
    fun release() {
        runCatching { audioRecord.stop() }
        runCatching { echoCanceler?.release() }
        runCatching { noiseSuppressor?.release() }
        runCatching { gainControl?.release() }
        runCatching { audioRecord.release() }
    }
}

class VoiceBiometricEngine(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 16000
        private const val FFT_SIZE = 512
        private const val FRAME_SIZE = 400 // 25ms
        private const val HOP_SIZE = 200   // 12.5ms
        private const val NUM_MEL_BANDS = 20
        private const val NUM_MFCC = 16
        private const val VECTOR_DIM = 24 // 16 MFCC (C1..C16) + 8 normalized spectral shape bands
    }

    private val hammingWindow = FloatArray(FRAME_SIZE) { n ->
        (0.54 - 0.46 * cos(2.0 * PI * n / (FRAME_SIZE - 1))).toFloat()
    }

    private val melFilters: Array<FloatArray> by lazy { buildMelFilterbank() }
    private val dctMatrix: Array<FloatArray> by lazy { buildDctMatrix() }

    @SuppressLint("MissingPermission")
    fun openProcessedAudioRecord(
        sampleRate: Int = SAMPLE_RATE,
        preferredBufferBytes: Int = 6400
    ): ProcessedAudioInput? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)
        val bufferSize = max(minBuf, preferredBufferBytes)

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            ?: runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            ?: return null

        val sessionId = record.audioSessionId
        val aec = runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            } else null
        }.onFailure { Log.w(TAG, "AEC unavailable", it) }.getOrNull()

        val ns = runCatching {
            if (NoiseSuppressor.isAvailable()) {
                NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            } else null
        }.onFailure { Log.w(TAG, "NoiseSuppressor unavailable", it) }.getOrNull()

        val agc = runCatching {
            if (AutomaticGainControl.isAvailable()) {
                AutomaticGainControl.create(sessionId)?.apply { enabled = true }
            } else null
        }.onFailure { Log.w(TAG, "AGC unavailable", it) }.getOrNull()

        return ProcessedAudioInput(record, aec, ns, agc)
    }

    suspend fun enrollSampleFromMic(
        durationMs: Long = 2700L,
        onProgress: (Float) -> Unit
    ): Result<VoiceprintSample> = withContext(Dispatchers.IO) {
        val input = openProcessedAudioRecord(SAMPLE_RATE, 6400)
            ?: return@withContext Result.failure(IllegalStateException("মাইক্রোফোন চালু করা যায়নি। পারমিশন পরীক্ষা করুন।"))

        val totalSamples = ((SAMPLE_RATE * durationMs) / 1000L).toInt()
        val captured = ShortArray(totalSamples)
        var offset = 0

        try {
            input.audioRecord.startRecording()
            val chunk = ShortArray(1600) // 100ms
            while (offset < totalSamples) {
                currentCoroutineContext().ensureActive()
                val toRead = min(chunk.size, totalSamples - offset)
                val read = input.audioRecord.read(chunk, 0, toRead)
                if (read > 0) {
                    chunk.copyInto(captured, destinationOffset = offset, startIndex = 0, endIndex = read)
                    offset += read
                    onProgress((offset.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f))
                } else {
                    break
                }
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        } finally {
            input.release()
        }

        if (offset < SAMPLE_RATE) {
            return@withContext Result.failure(IllegalStateException("অডিও যথেষ্ট বড় নয়। আবার চেষ্টা করুন।"))
        }

        val analysis = analyzeShorts(captured.copyOf(offset), strictNoiseFilter = false)
        if (analysis.voicedFrameCount < 10 || analysis.featureVector == null) {
            return@withContext Result.failure(
                IllegalStateException("পরিষ্কার কণ্ঠ পাওয়া যায়নি। মাইক্রোফোনের কাছে স্বাভাবিকভাবে বাংলায় বলুন।")
            )
        }

        Result.success(
            VoiceprintSample(
                featureVector = analysis.featureVector.toList(),
                medianPitchHz = analysis.medianPitchHz,
                voicedRatio = analysis.voicedRatio
            )
        )
    }

    fun mergeEnrolledSamples(samples: List<VoiceprintSample>): OwnerVoiceprintProfile {
        require(samples.isNotEmpty())
        val merged = FloatArray(VECTOR_DIM)
        var pitchSum = 0f
        var pitchCount = 0
        for (sample in samples) {
            val vec = sample.featureVector
            for (i in 0 until min(VECTOR_DIM, vec.size)) {
                merged[i] += vec[i]
            }
            if (sample.medianPitchHz in 75f..340f) {
                pitchSum += sample.medianPitchHz
                pitchCount++
            }
        }
        l2Normalize(merged)
        val avgPitch = if (pitchCount > 0) pitchSum / pitchCount else 155f

        val tempProfile = OwnerVoiceprintProfile(
            featureVector = merged.toList(),
            baselinePitchHz = avgPitch,
            sampleCount = samples.size,
            updatedAtMillis = System.currentTimeMillis()
        )

        // Calculate AI enrollment matching score for the owner's recorded samples
        val ratings = samples.map {
            computeMatchPercent(it.featureVector.toFloatArray(), it.medianPitchHz, tempProfile)
        }
        val benchmark = if (ratings.isNotEmpty()) {
            ratings.average().toInt().coerceIn(45, 80)
        } else {
            50
        }

        return tempProfile.copy(benchmarkRatingPercent = benchmark)
    }

    fun verifySampleAgainstProfile(
        sample: VoiceprintSample,
        profile: OwnerVoiceprintProfile,
        thresholdPercent: Int
    ): VoiceGateDecision {
        val score = computeMatchPercent(
            liveVec = sample.featureVector.toFloatArray(),
            livePitchHz = sample.medianPitchHz,
            profile = profile
        )
        val targetThreshold = if (profile.benchmarkRatingPercent in 40..85) profile.benchmarkRatingPercent else thresholdPercent
        val matched = score >= targetThreshold
        return VoiceGateDecision(
            isHumanSpeech = true,
            isOwnerMatched = matched,
            isNoiseBlocked = false,
            similarityPercent = score,
            pitchHz = sample.medianPitchHz,
            rmsLevel = 1000f,
            statusBn = if (matched) "আপনার কণ্ঠ ভেরিফাইড ($score% >= $targetThreshold%) ✓" else "ম্যাচ হয়নি ($score% < $targetThreshold%) ⊘"
        )
    }

    /**
     * Stateful ultra-low-latency sliding verifier for 50ms-100ms real-time PCM16 chunks.
     * Preserves Bengali unvoiced consonants inside active speech envelopes while blocking
     * stationary background noise and mismatched speakers in real time.
     */
    inner class RollingVerifier {
        private val rollingFloats = FloatArray(SAMPLE_RATE / 2) // 500ms sliding window
        private var filled = 0
        private var lastVoicedSpeechMs = 0L
        private var lastOwnerMatchedMs = 0L

        fun reset() {
            filled = 0
            lastVoicedSpeechMs = 0L
            lastOwnerMatchedMs = 0L
            rollingFloats.fill(0f)
        }

        fun evaluateChunk(
            pcm16Bytes: ByteArray,
            byteCount: Int,
            profile: OwnerVoiceprintProfile?,
            thresholdPercent: Int,
            strictNoiseFilter: Boolean,
            isPlaybackActive: Boolean
        ): VoiceGateDecision {
            val sampleCount = byteCount / 2
            if (sampleCount <= 0) {
                return VoiceGateDecision(false, false, false, 0, 0f, 0f, "নীরব")
            }

            val chunkShorts = ShortArray(sampleCount)
            var sumSq = 0.0
            for (i in 0 until sampleCount) {
                val lo = pcm16Bytes[i * 2].toInt() and 0xFF
                val hi = pcm16Bytes[i * 2 + 1].toInt()
                val s = ((hi shl 8) or lo).toShort()
                chunkShorts[i] = s
                val d = s.toDouble()
                sumSq += d * d
            }
            val rms = sqrt(sumSq / sampleCount).toFloat()
            val now = System.currentTimeMillis()

            // Quick silence/low-noise gate before FFT (keep slightly gentler threshold for fast onset)
            val minRms = (if (strictNoiseFilter) 265f else 190f) * (if (isPlaybackActive) 1.30f else 1f)
            if (rms < minRms * 0.65f) {
                return VoiceGateDecision(
                    isHumanSpeech = false,
                    isOwnerMatched = false,
                    isNoiseBlocked = false,
                    similarityPercent = 0,
                    pitchHz = 0f,
                    rmsLevel = rms,
                    statusBn = "অপেক্ষমান..."
                )
            }

            // Append normalized floats into sliding 500ms buffer
            appendToRolling(chunkShorts)

            // Fast check on current chunk
            val chunkAnalysis = analyzeShorts(chunkShorts, strictNoiseFilter = strictNoiseFilter)
            val inSpeechContinuation = (now - lastVoicedSpeechMs) <= 240L
            val inOwnerLatch = (now - lastOwnerMatchedMs) <= 360L

            if (chunkAnalysis.voicedFrameCount == 0) {
                // Inside active speech, allow unvoiced consonants/fricatives with sufficient energy only if owner latch is valid
                if (inSpeechContinuation && rms >= minRms * 0.72f && (profile == null || inOwnerLatch)) {
                    return VoiceGateDecision(
                        isHumanSpeech = true,
                        isOwnerMatched = true,
                        isNoiseBlocked = false,
                        similarityPercent = 88,
                        pitchHz = 0f,
                        rmsLevel = rms,
                        statusBn = "কথা শোনা যাচ্ছে (৮৮%) ✓"
                    )
                }
                if (rms < minRms) {
                    return VoiceGateDecision(
                        isHumanSpeech = false,
                        isOwnerMatched = false,
                        isNoiseBlocked = false,
                        similarityPercent = 0,
                        pitchHz = 0f,
                        rmsLevel = rms,
                        statusBn = "অপেক্ষমান..."
                    )
                }
                return VoiceGateDecision(
                    isHumanSpeech = false,
                    isOwnerMatched = false,
                    isNoiseBlocked = true,
                    similarityPercent = 0,
                    pitchHz = 0f,
                    rmsLevel = rms,
                    statusBn = "ব্যাকগ্রাউন্ড নয়েজ ফিল্টার হয়েছে"
                )
            }

            lastVoicedSpeechMs = now

            // Fast path: if no voiceprint profile lock is active, skip the heavy 500ms sliding FFT!
            if (profile == null || profile.featureVector.size < VECTOR_DIM) {
                lastOwnerMatchedMs = now
                return VoiceGateDecision(
                    isHumanSpeech = true,
                    isOwnerMatched = true,
                    isNoiseBlocked = false,
                    similarityPercent = 100,
                    pitchHz = chunkAnalysis.medianPitchHz,
                    rmsLevel = rms,
                    statusBn = "নয়েজ-মুক্ত মানব কণ্ঠ"
                )
            }

            // Use rolling buffer for stable speaker timbre matching
            val windowAnalysis = if (filled >= SAMPLE_RATE / 4) {
                val windowShorts = ShortArray(filled) { idx ->
                    (rollingFloats[idx] * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }
                analyzeShorts(windowShorts, strictNoiseFilter = strictNoiseFilter)
            } else {
                chunkAnalysis
            }

            val vec = windowAnalysis.featureVector ?: chunkAnalysis.featureVector
            val pitch = if (windowAnalysis.medianPitchHz > 0f) windowAnalysis.medianPitchHz else chunkAnalysis.medianPitchHz
            if (vec == null) {
                return VoiceGateDecision(
                    isHumanSpeech = false,
                    isOwnerMatched = false,
                    isNoiseBlocked = true,
                    similarityPercent = 0,
                    pitchHz = 0f,
                    rmsLevel = rms,
                    statusBn = "নয়েজ ব্লক করা হয়েছে"
                )
            }

            val score = computeMatchPercent(vec, pitch, profile)
            val effectiveThreshold = if (isPlaybackActive) min(88, thresholdPercent + 4) else thresholdPercent
            val matched = score >= effectiveThreshold
            if (matched) {
                lastOwnerMatchedMs = now
            } else {
                // Drop latch immediately when score is below threshold
                lastOwnerMatchedMs = 0L
            }

            return VoiceGateDecision(
                isHumanSpeech = true,
                isOwnerMatched = matched,
                isNoiseBlocked = false,
                similarityPercent = score,
                pitchHz = pitch,
                rmsLevel = rms,
                statusBn = if (matched) {
                    "আপনার কণ্ঠ ভেরিফাইড ($score%) ✓"
                } else {
                    "অন্য কণ্ঠ ব্লক করা হয়েছে ($score%) ⊘"
                }
            )
        }

        private fun appendToRolling(shorts: ShortArray) {
            val len = shorts.size
            if (len >= rollingFloats.size) {
                val start = len - rollingFloats.size
                for (i in rollingFloats.indices) {
                    rollingFloats[i] = shorts[start + i] / 32768f
                }
                filled = rollingFloats.size
                return
            }
            val keep = min(filled, rollingFloats.size - len)
            if (keep > 0) {
                val srcStart = filled - keep
                System.arraycopy(rollingFloats, srcStart, rollingFloats, 0, keep)
            }
            for (i in 0 until len) {
                rollingFloats[keep + i] = shorts[i] / 32768f
            }
            filled = keep + len
        }
    }

    private data class AcousticAnalysis(
        val featureVector: FloatArray?,
        val medianPitchHz: Float,
        val voicedFrameCount: Int,
        val voicedRatio: Float
    )

    private fun analyzeShorts(shorts: ShortArray, strictNoiseFilter: Boolean): AcousticAnalysis {
        if (shorts.size < FRAME_SIZE) {
            return AcousticAnalysis(null, 0f, 0, 0f)
        }

        val norm = FloatArray(shorts.size) { shorts[it] / 32768f }
        val minFrameRms = if (strictNoiseFilter) 0.0085f else 0.0065f
        val maxFlatness = if (strictNoiseFilter) 0.35f else 0.42f
        val minHarmonicity = if (strictNoiseFilter) 0.29f else 0.24f

        val vecAccum = FloatArray(VECTOR_DIM)
        val pitches = mutableListOf<Float>()
        var totalFrames = 0
        var voicedFrames = 0

        val re = FloatArray(FFT_SIZE)
        val im = FloatArray(FFT_SIZE)
        val magSq = FloatArray(FFT_SIZE / 2 + 1)
        val logMel = FloatArray(NUM_MEL_BANDS)

        var start = 0
        while (start + FRAME_SIZE <= norm.size) {
            totalFrames++

            // Frame RMS
            var sqSum = 0f
            for (i in 0 until FRAME_SIZE) {
                val v = norm[start + i]
                sqSum += v * v
            }
            val frameRms = sqrt(sqSum / FRAME_SIZE)
            if (frameRms < minFrameRms) {
                start += HOP_SIZE
                continue
            }

            // Pitch & harmonicity check via normalized autocorrelation (75Hz .. 340Hz)
            val (pitchHz, harmonicity) = estimatePitchAndHarmonicity(norm, start, FRAME_SIZE)
            if (harmonicity < minHarmonicity || pitchHz !in 75f..340f) {
                start += HOP_SIZE
                continue
            }

            // Window & zero-pad to 512 for FFT
            for (i in 0 until FRAME_SIZE) {
                re[i] = norm[start + i] * hammingWindow[i]
                im[i] = 0f
            }
            for (i in FRAME_SIZE until FFT_SIZE) {
                re[i] = 0f
                im[i] = 0f
            }
            fftInPlace(re, im)

            // Power spectrum + spectral flatness (200Hz .. 6500Hz -> bins 7..208)
            var logPowerSum = 0.0
            var powerSum = 0.0
            var flatnessBins = 0
            for (k in 0..FFT_SIZE / 2) {
                val p = re[k] * re[k] + im[k] * im[k]
                magSq[k] = p
                if (k in 7..208) {
                    val safeP = max(p.toDouble(), 1e-12)
                    logPowerSum += ln(safeP)
                    powerSum += safeP
                    flatnessBins++
                }
            }
            val geoMean = exp(logPowerSum / flatnessBins)
            val arithMean = powerSum / flatnessBins
            val flatness = if (arithMean > 1e-12) (geoMean / arithMean).toFloat() else 1f
            if (flatness > maxFlatness) {
                start += HOP_SIZE
                continue
            }

            // Log-Mel energies
            var melMean = 0f
            for (m in 0 until NUM_MEL_BANDS) {
                val filter = melFilters[m]
                var e = 0f
                for (k in 0..FFT_SIZE / 2) {
                    e += magSq[k] * filter[k]
                }
                val lm = ln(max(e, 1e-7f))
                logMel[m] = lm
                melMean += lm
            }
            melMean /= NUM_MEL_BANDS

            // 16 MFCCs with sine liftering so higher formants aren't swamped by C1 slope
            for (c in 0 until NUM_MFCC) {
                val dctRow = dctMatrix[c + 1]
                var sum = 0f
                for (m in 0 until NUM_MEL_BANDS) {
                    sum += logMel[m] * dctRow[m]
                }
                val lifter = 1.0f + 10.0f * sin(PI * (c + 1) / 22.0).toFloat()
                vecAccum[c] += (sum * lifter)
            }

            // 8 normalized spectral shape bands (mean-subtracted log-mel pair averages)
            for (b in 0 until 8) {
                val idx0 = (b * 2).coerceAtMost(NUM_MEL_BANDS - 1)
                val idx1 = (idx0 + 1).coerceAtMost(NUM_MEL_BANDS - 1)
                val idx2 = (idx0 + 2).coerceAtMost(NUM_MEL_BANDS - 1)
                val bandVal = ((logMel[idx0] + logMel[idx1] + logMel[idx2]) / 3f) - melMean
                vecAccum[NUM_MFCC + b] += bandVal * 3.5f
            }

            pitches.add(pitchHz)
            voicedFrames++
            start += HOP_SIZE
        }

        if (voicedFrames == 0) {
            return AcousticAnalysis(null, 0f, 0, 0f)
        }

        for (i in vecAccum.indices) {
            vecAccum[i] /= voicedFrames.toFloat()
        }
        l2Normalize(vecAccum)

        pitches.sort()
        val medianPitch = pitches[pitches.size / 2]
        val voicedRatio = if (totalFrames > 0) voicedFrames.toFloat() / totalFrames else 0f

        return AcousticAnalysis(
            featureVector = vecAccum,
            medianPitchHz = medianPitch,
            voicedFrameCount = voicedFrames,
            voicedRatio = voicedRatio
        )
    }

    fun computeMatchPercent(
        liveVec: FloatArray,
        livePitchHz: Float,
        profile: OwnerVoiceprintProfile
    ): Int {
        val ownerVec = profile.featureVector
        val dim = min(liveVec.size, ownerVec.size)
        if (dim == 0) return 0

        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in 0 until dim) {
            dot += liveVec[i] * ownerVec[i]
            normA += liveVec[i] * liveVec[i]
            normB += ownerVec[i] * ownerVec[i]
        }
        val cosine = if (normA > 1e-8f && normB > 1e-8f) {
            (dot / (sqrt(normA) * sqrt(normB))).coerceIn(-1f, 1f)
        } else {
            0f
        }

        // Calibrated speaker similarity mapping:
        // Liftered MFCCs + Spectral Shape:
        // - Different human voices typically have liftered cosine between 0.05 and 0.38
        // - Same owner voice typically has liftered cosine between 0.65 and 0.95
        // Map 0.35 to 0% and 0.85 to 100%:
        val rawTimbre = (((cosine - 0.35f) / 0.50f).coerceIn(0f, 1f)) * 100f

        // Natural speaking voice F0 pitch difference check:
        // Human natural pitch variance for the same speaker is tightly bounded within ±2.0 semitones.
        // A different person speaking will deviate noticeably (usually > 3.0 semitones).
        val pitchPenalty = if (livePitchHz in 75f..340f && profile.baselinePitchHz in 75f..340f) {
            val semitoneDiff = abs(12f * ln(livePitchHz / profile.baselinePitchHz) / ln(2f))
            if (semitoneDiff <= 2.0f) {
                0f
            } else {
                // Strict 15 points penalty per semitone deviation beyond natural pitch
                (semitoneDiff - 2.0f) * 15.0f
            }
        } else if (livePitchHz <= 0f) {
            6f
        } else {
            0f
        }

        val finalScore = (rawTimbre - pitchPenalty).toInt().coerceIn(1, 100)
        return finalScore
    }

    private fun estimatePitchAndHarmonicity(signal: FloatArray, offset: Int, len: Int): Pair<Float, Float> {
        val minLag = 47  // ~340 Hz
        val maxLag = 213 // ~75 Hz
        var bestLag = -1
        var bestCorr = 0f

        for (lag in minLag..maxLag) {
            if (lag >= len - 16) break
            var cross = 0f
            var e1 = 0f
            var e2 = 0f
            val limit = len - lag
            var i = 0
            while (i < limit) {
                val a = signal[offset + i]
                val b = signal[offset + i + lag]
                cross += a * b
                e1 += a * a
                e2 += b * b
                i += 2 // 2x stride gives identical F0 peak at half the CPU
            }
            val denom = sqrt(e1 * e2)
            if (denom > 1e-6f) {
                val r = cross / denom
                if (r > bestCorr) {
                    bestCorr = r
                    bestLag = lag
                }
            }
        }
        val pitch = if (bestLag > 0) SAMPLE_RATE.toFloat() / bestLag.toFloat() else 0f
        return pitch to bestCorr
    }

    private fun l2Normalize(vec: FloatArray) {
        var sq = 0f
        for (v in vec) sq += v * v
        val mag = sqrt(sq)
        if (mag > 1e-7f) {
            for (i in vec.indices) vec[i] /= mag
        }
    }

    private fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wlenRe = cos(ang).toFloat()
            val wlenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextWRe = wRe * wlenRe - wIm * wlenIm
                    wIm = wRe * wlenIm + wIm * wlenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    private fun buildMelFilterbank(): Array<FloatArray> {
        fun hzToMel(hz: Double) = 2595.0 * log10(1.0 + hz / 700.0)
        fun melToHz(mel: Double) = 700.0 * (Math.pow(10.0, mel / 2595.0) - 1.0)

        val lowMel = hzToMel(100.0)
        val highMel = hzToMel(7200.0)
        val melPoints = DoubleArray(NUM_MEL_BANDS + 2) { idx ->
            lowMel + (highMel - lowMel) * idx / (NUM_MEL_BANDS + 1)
        }
        val binPoints = IntArray(melPoints.size) { idx ->
            ((FFT_SIZE + 1) * melToHz(melPoints[idx]) / SAMPLE_RATE).toInt().coerceIn(0, FFT_SIZE / 2)
        }

        return Array(NUM_MEL_BANDS) { m ->
            FloatArray(FFT_SIZE / 2 + 1).apply {
                val left = binPoints[m]
                val center = max(left + 1, binPoints[m + 1])
                val right = max(center + 1, binPoints[m + 2])
                for (k in left until center) {
                    if (k in indices) this[k] = (k - left).toFloat() / (center - left).toFloat()
                }
                for (k in center..min(right, FFT_SIZE / 2)) {
                    if (k in indices) this[k] = (right - k).toFloat() / (right - center).toFloat()
                }
            }
        }
    }

    private fun buildDctMatrix(): Array<FloatArray> {
        val normFactor = sqrt(2.0 / NUM_MEL_BANDS).toFloat()
        return Array(NUM_MFCC + 1) { c ->
            FloatArray(NUM_MEL_BANDS) { m ->
                (normFactor * cos(PI * c * (m + 0.5) / NUM_MEL_BANDS)).toFloat()
            }
        }
    }
}
