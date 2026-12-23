package com.example.myapplication.playback

import kotlin.math.ln

/**
 * Turntable physics calculations where playback pitch is mechanically coupled to platter speed.
 */
object VinylPitchMath {
    const val MIN_SPEED = 0.50f
    const val MAX_SPEED = 1.50f
    const val STANDARD_RPM = 33.333f
    const val RPM_45_SPEED = 45f / 33.333f // ~1.35x

    /**
     * On a vinyl turntable, pitch ratio is directly equal to speed ratio.
     */
    fun pitchForSpeed(speed: Float): Float = speed.coerceIn(MIN_SPEED, MAX_SPEED)

    /**
     * Semitone offset: 12 * log2(speed).
     * 1.00x -> 0.00 st, 0.50x -> -12.00 st, 2.00x -> +12.00 st.
     */
    fun semitonesForSpeed(speed: Float): Float {
        val safe = speed.coerceIn(0.1f, 4f).toDouble()
        return (12.0 * ln(safe) / ln(2.0)).toFloat()
    }

    /**
     * Effective platter speed in RPM referenced to a 33 1/3 RPM LP.
     */
    fun rpmForSpeed(speed: Float): Float = STANDARD_RPM * speed

    /**
     * Percentage speed deviation relative to quartz lock (1.00x).
     */
    fun percentDeltaForSpeed(speed: Float): Float = (speed - 1.0f) * 100f

    /**
     * Resulting A4 concert pitch frequency (referenced to A4 = 440 Hz).
     */
    fun referenceHzForSpeed(speed: Float): Float = 440f * speed
}
