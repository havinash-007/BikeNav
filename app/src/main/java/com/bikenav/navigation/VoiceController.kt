package com.bikenav.navigation

import android.content.Context
import com.mapbox.bindgen.Expected
import com.mapbox.navigation.core.trip.session.VoiceInstructionsObserver
import com.mapbox.navigation.ui.base.util.MapboxNavigationConsumer
import com.mapbox.navigation.voice.api.MapboxSpeechApi
import com.mapbox.navigation.voice.api.MapboxVoiceInstructionsPlayer
import com.mapbox.navigation.voice.model.SpeechAnnouncement
import com.mapbox.navigation.voice.model.SpeechError
import com.mapbox.navigation.voice.model.SpeechValue
import com.mapbox.navigation.voice.model.SpeechVolume
import java.util.Locale

class VoiceController(context: Context) {
    private val language = Locale.getDefault().toLanguageTag()
    private val speechApi = MapboxSpeechApi(context, language)
    private val player = MapboxVoiceInstructionsPlayer(context, language)
    @Volatile private var muted = false

    private val playerCallback = MapboxNavigationConsumer<SpeechAnnouncement> { announcement ->
        speechApi.clean(announcement)
    }

    private val speechCallback = MapboxNavigationConsumer<Expected<SpeechError, SpeechValue>> { expected ->
        expected.fold(
            { error -> player.play(error.fallback, playerCallback) },
            { value -> player.play(value.announcement, playerCallback) },
        )
    }

    val observer = VoiceInstructionsObserver { instructions ->
        if (!muted) speechApi.generate(instructions, speechCallback)
    }

    fun setMuted(value: Boolean) {
        muted = value
        player.volume(SpeechVolume(if (value) 0f else 1f))
    }

    fun shutdown() {
        speechApi.cancel()
        player.shutdown()
    }
}
