package com.example.game

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log

object SoundSynth {
    private var toneGen: ToneGenerator? = null

    init {
        try {
            // Volume 85 out of 100
            toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
        } catch (e: Exception) {
            Log.e("SoundSynth", "Could not initialize ToneGenerator", e)
        }
    }

    fun playShoot() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 75)
        } catch (e: Exception) {
            // Silently handle
        }
    }

    fun playPop() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_CDMA_PIP, 50)
        } catch (e: Exception) {
            // Silently handle
        }
    }

    fun playDrop() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 60)
        } catch (e: Exception) {
            // Silently handle
        }
    }

    fun playBomb() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 180)
        } catch (e: Exception) {
            // Silently handle
        }
    }

    fun playWin() {
        try {
            // Success sound sequence
            toneGen?.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 300)
        } catch (e: Exception) {
            // Silently handle
        }
    }

    fun playGameOver() {
        try {
            // Sad tone sequence
            toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 400)
        } catch (e: Exception) {
            // Silently handle
        }
    }
}
