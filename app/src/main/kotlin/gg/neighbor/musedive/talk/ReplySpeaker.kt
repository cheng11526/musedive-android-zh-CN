// Copyright 2026 notef
// SPDX-License-Identifier: Apache-2.0

package gg.neighbor.musedive.talk

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import gg.neighbor.musedive.core.cue.FinishNotice
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Speaks Muse's replies with the phone's text-to-speech (Muse answers gadgets in text). */
class ReplySpeaker(private val context: Context) {
    private val ready = CompletableDeferred<Boolean>()
    private val pending = AtomicInteger(0)
    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).build())
        .build()

    private val tts: TextToSpeech = TextToSpeech(context) { status -> ready.complete(status == TextToSpeech.SUCCESS) }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = finished()
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finished()
            override fun onStop(utteranceId: String?, interrupted: Boolean) = finished()
        })
    }

    suspend fun speak(reply: String) {
        if (!ready.await()) return
        val text = FinishNotice.speakable(reply).trim()
        if (text.isEmpty()) return
        if (pending.getAndIncrement() == 0) {
            _speaking.value = true
            audio.requestAudioFocus(focus)
        }
        applyVoice(text)
        tts.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).build())
        tts.speak(text, TextToSpeech.QUEUE_ADD, null, "reply-${System.nanoTime()}")
    }

    fun stop() {
        tts.stop()
        pending.set(0)
        idle()
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }

    /**
     * Picks the voice for this reply. The phone's default is usually a female voice, so unless
     * the owner chose the system default, look for a male voice in the reply's language and
     * lower the pitch a little for a deep, steady middle-aged tone. If the engine has no male
     * voice in that language, any voice in it is used with the pitch lowered further.
     */
    private fun applyVoice(text: String) {
        val locale = when {
            KANA.containsMatchIn(text) -> Locale.JAPANESE
            HAN.containsMatchIn(text) -> Locale.SIMPLIFIED_CHINESE
            else -> Locale.getDefault()
        }
        runCatching { tts.language = locale }
        if (!VoiceChoice.dadVoice(context)) {
            runCatching { tts.defaultVoice?.let { tts.voice = it } }
            runCatching { tts.setPitch(1.0f); tts.setSpeechRate(1.0f) }
            return
        }
        val candidates = runCatching { tts.voices.orEmpty() }.getOrDefault(emptySet())
            .filter { it.locale?.language == locale.language }
        val male = candidates.filter { genderScore(it) > 0 }
            .maxWithOrNull(compareBy({ genderScore(it) }, { !it.isNetworkConnectionRequired }, { it.quality }))
        val chosen = male ?: candidates
            .maxWithOrNull(compareBy({ genderScore(it) }, { !it.isNetworkConnectionRequired }, { it.quality }))
        if (chosen != null) runCatching { tts.voice = chosen }
        // A real male voice only needs a touch lower; a female fallback needs more.
        runCatching {
            tts.setPitch(if (male != null) 0.85f else 0.75f)
            tts.setSpeechRate(0.94f)
        }
    }

    /** Positive when the voice's name/features say male, negative when they say female. */
    private fun genderScore(voice: Voice): Int {
        val haystack = (voice.name + " " + voice.features.joinToString(" ")).lowercase()
        // Female first: "female" contains "male" and "woman" contains "man".
        return when {
            FEMALE_HINTS.any { it in haystack } -> -2
            MALE_HINTS.any { it in haystack } -> 2
            else -> 0
        }
    }

    private fun finished() {
        if (pending.decrementAndGet() <= 0) {
            pending.set(0)
            idle()
        }
    }

    private fun idle() {
        _speaking.value = false
        audio.abandonAudioFocusRequest(focus)
    }

    private companion object {
        /** Kana: the reply is Japanese whatever the phone's language. */
        val KANA = Regex("[\\u3040-\\u30ff]")

        /** Han characters without kana: read as Chinese, not Japanese. */
        val HAN = Regex("[\\u4e00-\\u9fff]")

        // Engines expose no gender API, so go by name: explicit markers plus the well-known
        // male/female voice names used by Google, Microsoft, iFlytek and vendor engines.
        val MALE_HINTS = listOf(
            "male", "man", "男", "xiaofeng", "xiaogang", "xiaoming", "yunyang", "yunxi",
            "yunjian", "yunye", "yunfeng", "yunhao", "yunze", "kangkang", "dawei",
        )
        val FEMALE_HINTS = listOf(
            "female", "woman", "女", "xiaoxiao", "xiaoyi", "xiaobei", "xiaoni", "xiaoyan",
            "xiaomei", "yunxia", "huihui", "yaoyao", "tingting",
        )
    }
}
