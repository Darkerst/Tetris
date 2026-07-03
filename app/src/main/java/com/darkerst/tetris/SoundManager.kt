package com.darkerst.tetris

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Simple sound-effect player built on [ToneGenerator], so no audio asset files
 * are needed. Not thread-safe; intended for use from the main/UI thread only.
 */
class SoundManager {
    private var toneGenerator: ToneGenerator? = null
    var enabled: Boolean = true

    private fun generator(): ToneGenerator? {
        if (toneGenerator == null) {
            toneGenerator = try {
                ToneGenerator(AudioManager.STREAM_MUSIC, 70)
            } catch (_: RuntimeException) {
                null
            }
        }
        return toneGenerator
    }

    private fun play(tone: Int, durationMs: Int) {
        if (!enabled) return
        generator()?.startTone(tone, durationMs)
    }

    fun move() = play(ToneGenerator.TONE_PROP_BEEP, 20)
    fun rotate() = play(ToneGenerator.TONE_PROP_BEEP2, 25)
    fun softDrop() = play(ToneGenerator.TONE_PROP_BEEP, 15)
    fun hardDrop() = play(ToneGenerator.TONE_CDMA_PIP, 60)
    fun lineClear() = play(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 120)
    fun levelUp() = play(ToneGenerator.TONE_CDMA_CONFIRM, 150)
    fun gameOver() = play(ToneGenerator.TONE_CDMA_ABBR_ALERT, 400)
    fun uiTap() = play(ToneGenerator.TONE_PROP_BEEP, 20)

    fun release() {
        toneGenerator?.release()
        toneGenerator = null
    }
}
