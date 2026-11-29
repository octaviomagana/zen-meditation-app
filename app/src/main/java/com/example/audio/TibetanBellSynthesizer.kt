package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.example.model.BellTone
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin offline acoustic Tibetan bell and singing bowl synthesizer.
 * Uses multi-partial harmonic synthesis, subtle beating shimmer, and natural exponential decay
 * rendered to PCM 16-bit audio via Android AudioTrack.
 */
class TibetanBellSynthesizer(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val pcmCache = mutableMapOf<BellTone, ShortArray>()
    private val activeTracks = mutableListOf<AudioTrack>()
    private var sequenceJob: Job? = null

    fun preview(tone: BellTone) {
        sequenceJob?.cancel()
        stopAllTracks()
        sequenceJob = scope.launch {
            playSingleInternal(tone)
        }
    }

    fun playSingle(tone: BellTone) {
        scope.launch {
            playSingleInternal(tone)
        }
    }

    fun playTripleEndSequence(
        tone: BellTone,
        onStrike: (Int) -> Unit = {}
    ) {
        sequenceJob?.cancel()
        sequenceJob = scope.launch {
            for (strike in 1..3) {
                onStrike(strike)
                playSingleInternal(tone)
                if (strike < 3) {
                    delay(TRIPLE_BELL_GAP_MS)
                }
            }
        }
    }

    fun stopAll() {
        sequenceJob?.cancel()
        sequenceJob = null
        stopAllTracks()
    }

    private suspend fun playSingleInternal(tone: BellTone) {
        val pcm = synchronized(pcmCache) {
            pcmCache.getOrPut(tone) { synthesizeBellPcm(tone) }
        }

        val focusRequest = requestAudioFocus()
        val bufferBytes = pcm.size * 2

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Throwable) {
            abandonAudioFocus(focusRequest)
            return
        }

        try {
            val written = track.write(pcm, 0, pcm.size)
            if (written <= 0) {
                track.release()
                abandonAudioFocus(focusRequest)
                return
            }
            synchronized(activeTracks) {
                activeTracks.add(track)
            }
            track.play()
            delay((tone.durationSeconds * 1000f).toLong() + 150L)
        } catch (_: Throwable) {
            // Gracefully ignore cancellation/audio interruptions
        } finally {
            synchronized(activeTracks) {
                activeTracks.remove(track)
            }
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
            abandonAudioFocus(focusRequest)
        }
    }

    private fun synthesizeBellPcm(tone: BellTone): ShortArray {
        val totalSamples = (SAMPLE_RATE * tone.durationSeconds).toInt().coerceAtLeast(1)
        val output = ShortArray(totalSamples)
        val attackSamples = (SAMPLE_RATE * 0.016f).toInt().coerceAtLeast(1)
        val fadeOutSamples = (SAMPLE_RATE * 0.12f).toInt().coerceAtLeast(1)
        val twoPi = 2.0 * PI

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()

            val attackEnv = if (i < attackSamples) {
                val p = i.toDouble() / attackSamples.toDouble()
                p * p
            } else {
                1.0
            }

            val tailEnv = if (i > totalSamples - fadeOutSamples) {
                val rem = (totalSamples - i).toDouble() / fadeOutSamples.toDouble()
                rem.coerceIn(0.0, 1.0)
            } else {
                1.0
            }

            var sampleSum = 0.0
            for (pIdx in tone.harmonicRatios.indices) {
                val ratio = tone.harmonicRatios[pIdx].toDouble()
                val amp = tone.harmonicAmplitudes[pIdx].toDouble()
                val freq = tone.baseFreqHz * ratio
                // Higher overtones decay naturally faster than the fundamental hum
                val partialDecay = tone.decaySeconds / (1.0 + pIdx * 0.65)
                val decayEnv = exp(-t / partialDecay)

                val wave = if (tone.beatHz > 0f && pIdx <= 1) {
                    val f1 = freq - (tone.beatHz * 0.5)
                    val f2 = freq + (tone.beatHz * 0.5)
                    0.5 * (sin(twoPi * f1 * t) + sin(twoPi * f2 * t))
                } else {
                    sin(twoPi * freq * t)
                }

                sampleSum += amp * decayEnv * wave
            }

            val shaped = tanh(sampleSum * 1.15) * attackEnv * tailEnv * 0.85
            output[i] = (shaped * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return output
    }

    private fun stopAllTracks() {
        val snapshot = synchronized(activeTracks) {
            val copy = activeTracks.toList()
            activeTracks.clear()
            copy
        }
        snapshot.forEach { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        }
    }

    private fun requestAudioFocus(): AudioFocusRequest? {
        val manager = audioManager ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .build()
            runCatching { manager.requestAudioFocus(req) }
            req
        } else {
            null
        }
    }

    private fun abandonAudioFocus(request: AudioFocusRequest?) {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
            runCatching { manager.abandonAudioFocusRequest(request) }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        const val TRIPLE_BELL_GAP_MS = 2_800L
    }
}
