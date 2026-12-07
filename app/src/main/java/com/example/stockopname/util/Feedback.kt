package com.example.stockopname.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Bunyi "bip" + getar saat barcode terbaca. */
class ScanFeedback(context: Context) {
    private val tone = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    fun play(success: Boolean) {
        tone?.startTone(if (success) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_SUP_ERROR, if (success) 120 else 400)
        vibrator?.vibrate(VibrationEffect.createOneShot(if (success) 60 else 300, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun release() { tone?.release() }
}
