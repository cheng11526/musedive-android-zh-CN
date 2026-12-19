// Copyright 2026 notef
// SPDX-License-Identifier: Apache-2.0

package gg.neighbor.musedive.talk

import android.content.Context

/** Whether replies are read in the deep male voice or the phone's default voice. */
object VoiceChoice {
    private fun prefs(context: Context) = context.getSharedPreferences("voice", Context.MODE_PRIVATE)

    /** Deep male voice unless the owner picked the system default in Details. */
    fun dadVoice(context: Context): Boolean = prefs(context).getBoolean("dad", true)

    fun choose(context: Context, dad: Boolean) {
        prefs(context).edit().putBoolean("dad", dad).apply()
    }
}
