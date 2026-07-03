package com.darkerst.tetris

import android.content.Context

/** Persists the player's best score across sessions using SharedPreferences. */
object HighScoreStore {
    private const val PREFS_NAME = "highscore_prefs"
    private const val KEY_HIGH_SCORE = "high_score"

    fun getHighScore(context: Context): Int =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_HIGH_SCORE, 0)

    /** Saves [score] as the new high score if it beats the current one. Returns true if it's a new record. */
    fun saveIfHighScore(context: Context, score: Int): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getInt(KEY_HIGH_SCORE, 0)
        if (score > current) {
            prefs.edit().putInt(KEY_HIGH_SCORE, score).apply()
            return true
        }
        return false
    }
}
