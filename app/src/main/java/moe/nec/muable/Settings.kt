/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable

import android.content.Context
import android.content.SharedPreferences
import android.view.Gravity
import androidx.preference.PreferenceManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import se.lublin.humla.Constants

/**
 * Immutable snapshot of user preferences for reactive Compose observation.
 */
data class SettingsState(
    val inputMethod: String = Settings.ARRAY_INPUT_METHOD_VOICE,
    val vadThreshold: Int = Settings.DEFAULT_THRESHOLD,
    val pushToTalkKey: Int = Settings.DEFAULT_PUSH_KEY,
    val hotCorner: String = Settings.DEFAULT_HOT_CORNER,
    val hidePushToTalkButton: Boolean = Settings.DEFAULT_PUSH_BUTTON_HIDE,
    val togglePushToTalk: Boolean = Settings.DEFAULT_PTT_TOGGLE,
    val inputSampleRate: Int = Settings.DEFAULT_RATE.toInt(),
    val inputQuality: Int = Settings.DEFAULT_INPUT_QUALITY,
    val amplitudeBoost: Int = Settings.DEFAULT_AMPLITUDE_BOOST,
    val chatNotify: Boolean = Settings.DEFAULT_CHAT_NOTIFY,
    val useTts: Boolean = Settings.DEFAULT_USE_TTS,
    val shortTtsMessages: Boolean = Settings.DEFAULT_SHORT_TTS_MESSAGES,
    val autoReconnect: Boolean = Settings.DEFAULT_AUTO_RECONNECT,
    val theme: String = Settings.DEFAULT_THEME,
    val language: String = Settings.DEFAULT_LANGUAGE,
    val pttButtonHeight: Int = Settings.DEFAULT_PTT_BUTTON_HEIGHT,
    val defaultCertificateId: Long = -1L,
    val defaultUsername: String = Settings.DEFAULT_DEFAULT_USERNAME,
    val forceTcp: Boolean = Settings.DEFAULT_FORCE_TCP,
    val useTor: Boolean = Settings.DEFAULT_USE_TOR,
    val disableOpus: Boolean = Settings.DEFAULT_DISABLE_OPUS,
    val muted: Boolean = Settings.DEFAULT_MUTED,
    val deafened: Boolean = Settings.DEFAULT_DEAFENED,
    val firstRun: Boolean = Settings.DEFAULT_FIRST_RUN,
    val loadExternalImages: Boolean = Settings.DEFAULT_LOAD_IMAGES,
    val framesPerPacket: Int = Settings.DEFAULT_FRAMES_PER_PACKET.toInt(),
    val halfDuplex: Boolean = Settings.DEFAULT_HALF_DUPLEX,
    val handsetMode: Boolean = Settings.DEFAULT_HANDSET_MODE,
    val pttSound: Boolean = Settings.DEFAULT_PTT_SOUND,
    val preprocessorEnabled: Boolean = Settings.DEFAULT_PREPROCESSOR_ENABLED,
    val echoCancellationMethod: String = Settings.DEFAULT_ECHO_CANCELLATION_METHOD,
    val stayAwake: Boolean = Settings.DEFAULT_STAY_AWAKE,
    val showUserCount: Boolean = Settings.DEFAULT_SHOW_USER_COUNT,
    val startUpInPinnedMode: Boolean = Settings.DEFAULT_START_UP_IN_PINNED_MODE,
    val keepAliveSilentAudio: Boolean = Settings.DEFAULT_KEEP_ALIVE_SILENT_AUDIO,
    val keepAliveWakeLock: Boolean = Settings.DEFAULT_KEEP_ALIVE_WAKE_LOCK,
    val keepAliveExcludeRecents: Boolean = Settings.DEFAULT_KEEP_ALIVE_EXCLUDE_RECENTS,
    val keepAliveShizuku: Boolean = Settings.DEFAULT_KEEP_ALIVE_SHIZUKU,
    val keepAliveRoot: Boolean = Settings.DEFAULT_KEEP_ALIVE_ROOT,
)

/**
 * Universal settings access preserving all upstream Mumla SharedPreferences keys and defaults.
 */
class Settings private constructor(context: Context) {

    private val preferences: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    private val _state = MutableStateFlow(readSnapshot())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _state.value = readSnapshot()
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun readSnapshot(): SettingsState {
        return SettingsState(
            inputMethod = getInputMethod(),
            vadThreshold = preferences.getInt(PREF_THRESHOLD, DEFAULT_THRESHOLD),
            pushToTalkKey = getPushToTalkKey(),
            hotCorner = getHotCorner(),
            hidePushToTalkButton = !isPushToTalkButtonShown(),
            togglePushToTalk = isPushToTalkToggle(),
            inputSampleRate = getInputSampleRate(),
            inputQuality = getInputQuality(),
            amplitudeBoost = preferences.getInt(PREF_AMPLITUDE_BOOST, DEFAULT_AMPLITUDE_BOOST),
            chatNotify = isChatNotifyEnabled(),
            useTts = isTextToSpeechEnabled(),
            shortTtsMessages = isShortTextToSpeechMessagesEnabled(),
            autoReconnect = isAutoReconnectEnabled(),
            theme = getTheme(),
            language = getLanguage(),
            pttButtonHeight = getPTTButtonHeight(),
            defaultCertificateId = getDefaultCertificate(),
            defaultUsername = getDefaultUsername(),
            forceTcp = isTcpForced(),
            useTor = isTorEnabled(),
            disableOpus = isOpusDisabled(),
            muted = isMuted(),
            deafened = isDeafened(),
            firstRun = isFirstRun(),
            loadExternalImages = shouldLoadExternalImages(),
            framesPerPacket = getFramesPerPacket(),
            halfDuplex = isHalfDuplex(),
            handsetMode = isHandsetMode(),
            pttSound = isPttSoundEnabled(),
            preprocessorEnabled = isPreprocessorEnabled(),
            echoCancellationMethod = getEchoCancellationMethod(),
            stayAwake = shouldStayAwake(),
            showUserCount = shouldShowUserCount(),
            startUpInPinnedMode = shouldStartUpInPinnedMode(),
            keepAliveSilentAudio = isKeepAliveSilentAudioEnabled(),
            keepAliveWakeLock = isKeepAliveWakeLockEnabled(),
            keepAliveExcludeRecents = isKeepAliveExcludeRecentsEnabled(),
            keepAliveShizuku = isKeepAliveShizukuEnabled(),
            keepAliveRoot = isKeepAliveRootEnabled(),
        )
    }

    fun getInputMethod(): String {
        val method = preferences.getString(PREF_INPUT_METHOD, ARRAY_INPUT_METHOD_VOICE)
        return if (method != null && ARRAY_INPUT_METHODS.contains(method)) {
            method
        } else {
            ARRAY_INPUT_METHOD_VOICE
        }
    }

    fun getHumlaInputMethod(): Int = when (val inputMethod = getInputMethod()) {
        ARRAY_INPUT_METHOD_VOICE -> Constants.TRANSMIT_VOICE_ACTIVITY
        ARRAY_INPUT_METHOD_PTT -> Constants.TRANSMIT_PUSH_TO_TALK
        ARRAY_INPUT_METHOD_CONTINUOUS -> Constants.TRANSMIT_CONTINUOUS
        else -> throw RuntimeException("Could not convert input method '$inputMethod' to a Humla input method id!")
    }

    fun setInputMethod(inputMethod: String) {
        if (!ARRAY_INPUT_METHODS.contains(inputMethod)) {
            throw RuntimeException("Invalid input method $inputMethod")
        }
        preferences.edit().putString(PREF_INPUT_METHOD, inputMethod).apply()
    }

    fun getInputSampleRate(): Int =
        (preferences.getString(PREF_INPUT_RATE, DEFAULT_RATE) ?: DEFAULT_RATE).toIntOrNull()
            ?: DEFAULT_RATE.toInt()

    fun setInputSampleRate(rate: Int) {
        preferences.edit().putString(PREF_INPUT_RATE, rate.toString()).apply()
    }

    fun getInputQuality(): Int =
        preferences.getInt(PREF_INPUT_QUALITY, DEFAULT_INPUT_QUALITY)

    fun setInputQuality(bitrateBps: Int) {
        preferences.edit().putInt(PREF_INPUT_QUALITY, bitrateBps).apply()
    }

    fun getAmplitudeBoostMultiplier(): Float =
        preferences.getInt(PREF_AMPLITUDE_BOOST, DEFAULT_AMPLITUDE_BOOST) / 100f

    fun setAmplitudeBoostPercent(percent: Int) {
        preferences.edit().putInt(PREF_AMPLITUDE_BOOST, percent).apply()
    }

    fun getDetectionThreshold(): Float =
        preferences.getInt(PREF_THRESHOLD, DEFAULT_THRESHOLD) / 100f

    fun setDetectionThresholdPercent(percent: Int) {
        preferences.edit().putInt(PREF_THRESHOLD, percent).apply()
    }

    fun getPushToTalkKey(): Int =
        preferences.getInt(PREF_PUSH_KEY, DEFAULT_PUSH_KEY)

    fun setPushToTalkKey(keyCode: Int) {
        preferences.edit().putInt(PREF_PUSH_KEY, keyCode).apply()
    }

    fun getHotCorner(): String =
        preferences.getString(PREF_HOT_CORNER_KEY, DEFAULT_HOT_CORNER) ?: DEFAULT_HOT_CORNER

    fun setHotCorner(value: String) {
        preferences.edit().putString(PREF_HOT_CORNER_KEY, value).apply()
    }

    fun isHotCornerEnabled(): Boolean =
        getHotCorner() != ARRAY_HOT_CORNER_NONE

    fun getHotCornerGravity(): Int = when (getHotCorner()) {
        ARRAY_HOT_CORNER_BOTTOM_LEFT -> Gravity.LEFT or Gravity.BOTTOM
        ARRAY_HOT_CORNER_BOTTOM_RIGHT -> Gravity.RIGHT or Gravity.BOTTOM
        ARRAY_HOT_CORNER_TOP_LEFT -> Gravity.LEFT or Gravity.TOP
        ARRAY_HOT_CORNER_TOP_RIGHT -> Gravity.RIGHT or Gravity.TOP
        else -> 0
    }

    fun getPTTButtonHeight(): Int =
        preferences.getInt(PREF_PTT_BUTTON_HEIGHT, DEFAULT_PTT_BUTTON_HEIGHT)

    fun setPTTButtonHeight(heightDp: Int) {
        preferences.edit().putInt(PREF_PTT_BUTTON_HEIGHT, heightDp).apply()
    }

    fun getDefaultCertificate(): Long =
        preferences.getLong(PREF_CERT_ID, -1L)

    fun setDefaultCertificateId(defaultCertificateId: Long) {
        preferences.edit().putLong(PREF_CERT_ID, defaultCertificateId).apply()
    }

    fun disableCertificate() {
        preferences.edit().putLong(PREF_CERT_ID, -1L).apply()
    }

    fun isUsingCertificate(): Boolean = getDefaultCertificate() >= 0

    fun getDefaultUsername(): String =
        preferences.getString(PREF_DEFAULT_USERNAME, DEFAULT_DEFAULT_USERNAME) ?: DEFAULT_DEFAULT_USERNAME

    fun setDefaultUsername(username: String) {
        preferences.edit().putString(PREF_DEFAULT_USERNAME, username).apply()
    }

    fun isPushToTalkToggle(): Boolean =
        preferences.getBoolean(PREF_PTT_TOGGLE, DEFAULT_PTT_TOGGLE)

    fun setPushToTalkToggle(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_PTT_TOGGLE, enabled).apply()
    }

    fun isPushToTalkButtonShown(): Boolean =
        !preferences.getBoolean(PREF_PUSH_BUTTON_HIDE_KEY, DEFAULT_PUSH_BUTTON_HIDE)

    fun setPushToTalkButtonHidden(hidden: Boolean) {
        preferences.edit().putBoolean(PREF_PUSH_BUTTON_HIDE_KEY, hidden).apply()
    }

    fun isChatNotifyEnabled(): Boolean =
        preferences.getBoolean(PREF_CHAT_NOTIFY, DEFAULT_CHAT_NOTIFY)

    fun setChatNotifyEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_CHAT_NOTIFY, enabled).apply()
    }

    fun isTextToSpeechEnabled(): Boolean =
        preferences.getBoolean(PREF_USE_TTS, DEFAULT_USE_TTS)

    fun setTextToSpeechEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_USE_TTS, enabled).apply()
    }

    fun isShortTextToSpeechMessagesEnabled(): Boolean =
        preferences.getBoolean(PREF_SHORT_TTS_MESSAGES, DEFAULT_SHORT_TTS_MESSAGES)

    fun setShortTextToSpeechMessagesEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_SHORT_TTS_MESSAGES, enabled).apply()
    }

    fun isAutoReconnectEnabled(): Boolean =
        preferences.getBoolean(PREF_AUTO_RECONNECT, DEFAULT_AUTO_RECONNECT)

    fun setAutoReconnectEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_AUTO_RECONNECT, enabled).apply()
    }

    fun isTcpForced(): Boolean =
        preferences.getBoolean(PREF_FORCE_TCP, DEFAULT_FORCE_TCP)

    fun setTcpForced(forced: Boolean) {
        preferences.edit().putBoolean(PREF_FORCE_TCP, forced).apply()
    }

    fun isOpusDisabled(): Boolean =
        preferences.getBoolean(PREF_DISABLE_OPUS, DEFAULT_DISABLE_OPUS)

    fun setOpusDisabled(disabled: Boolean) {
        preferences.edit().putBoolean(PREF_DISABLE_OPUS, disabled).apply()
    }

    fun isTorEnabled(): Boolean =
        preferences.getBoolean(PREF_USE_TOR, DEFAULT_USE_TOR)

    fun setTorEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_USE_TOR, enabled).apply()
    }

    fun disableTor() = setTorEnabled(false)

    fun isMuted(): Boolean =
        preferences.getBoolean(PREF_MUTED, DEFAULT_MUTED)

    fun isDeafened(): Boolean =
        preferences.getBoolean(PREF_DEAFENED, DEFAULT_DEAFENED)

    fun setMutedAndDeafened(muted: Boolean, deafened: Boolean) {
        preferences.edit()
            .putBoolean(PREF_MUTED, muted)
            .putBoolean(PREF_DEAFENED, deafened)
            .apply()
    }

    fun isFirstRun(): Boolean =
        preferences.getBoolean(PREF_FIRST_RUN, DEFAULT_FIRST_RUN)

    fun setFirstRun(run: Boolean) {
        preferences.edit().putBoolean(PREF_FIRST_RUN, run).apply()
    }

    fun shouldLoadExternalImages(): Boolean =
        preferences.getBoolean(PREF_LOAD_IMAGES, DEFAULT_LOAD_IMAGES)

    fun setLoadExternalImages(load: Boolean) {
        preferences.edit().putBoolean(PREF_LOAD_IMAGES, load).apply()
    }

    fun getFramesPerPacket(): Int =
        (preferences.getString(PREF_FRAMES_PER_PACKET, DEFAULT_FRAMES_PER_PACKET)
            ?: DEFAULT_FRAMES_PER_PACKET).toIntOrNull() ?: DEFAULT_FRAMES_PER_PACKET.toInt()

    fun setFramesPerPacket(frames: Int) {
        preferences.edit().putString(PREF_FRAMES_PER_PACKET, frames.toString()).apply()
    }

    fun isHalfDuplex(): Boolean =
        preferences.getBoolean(PREF_HALF_DUPLEX, DEFAULT_HALF_DUPLEX)

    fun setHalfDuplex(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_HALF_DUPLEX, enabled).apply()
    }

    fun isHandsetMode(): Boolean =
        preferences.getBoolean(PREF_HANDSET_MODE, DEFAULT_HANDSET_MODE)

    fun setHandsetMode(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_HANDSET_MODE, enabled).apply()
    }

    fun isPttSoundEnabled(): Boolean =
        preferences.getBoolean(PREF_PTT_SOUND, DEFAULT_PTT_SOUND)

    fun setPttSoundEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_PTT_SOUND, enabled).apply()
    }

    fun isPreprocessorEnabled(): Boolean =
        preferences.getBoolean(PREF_PREPROCESSOR_ENABLED, DEFAULT_PREPROCESSOR_ENABLED)

    fun setPreprocessorEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_PREPROCESSOR_ENABLED, enabled).apply()
    }

    fun getEchoCancellationMethod(): String =
        preferences.getString(PREF_ECHO_CANCELLATION_METHOD, DEFAULT_ECHO_CANCELLATION_METHOD)
            ?: DEFAULT_ECHO_CANCELLATION_METHOD

    fun setEchoCancellationMethod(method: String) {
        preferences.edit().putString(PREF_ECHO_CANCELLATION_METHOD, method).apply()
    }

    fun shouldStayAwake(): Boolean =
        preferences.getBoolean(PREF_STAY_AWAKE, DEFAULT_STAY_AWAKE)

    fun setStayAwake(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_STAY_AWAKE, enabled).apply()
    }

    fun shouldShowUserCount(): Boolean =
        preferences.getBoolean(PREF_SHOW_USER_COUNT, DEFAULT_SHOW_USER_COUNT)

    fun setShowUserCount(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_SHOW_USER_COUNT, enabled).apply()
    }

    fun shouldStartUpInPinnedMode(): Boolean =
        preferences.getBoolean(PREF_START_UP_IN_PINNED_MODE, DEFAULT_START_UP_IN_PINNED_MODE)

    fun setStartUpInPinnedMode(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_START_UP_IN_PINNED_MODE, enabled).apply()
    }

    fun getTheme(): String =
        preferences.getString(PREF_THEME, DEFAULT_THEME) ?: DEFAULT_THEME

    fun setTheme(theme: String) {
        preferences.edit().putString(PREF_THEME, theme).apply()
    }

    fun getLanguage(): String =
        preferences.getString(PREF_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE

    fun setLanguage(language: String) {
        preferences.edit().putString(PREF_LANGUAGE, language).apply()
    }

    fun isKeepAliveSilentAudioEnabled(): Boolean =
        preferences.getBoolean(PREF_KEEP_ALIVE_SILENT_AUDIO, DEFAULT_KEEP_ALIVE_SILENT_AUDIO)

    fun setKeepAliveSilentAudioEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_KEEP_ALIVE_SILENT_AUDIO, enabled).apply()
    }

    fun isKeepAliveWakeLockEnabled(): Boolean =
        preferences.getBoolean(PREF_KEEP_ALIVE_WAKE_LOCK, DEFAULT_KEEP_ALIVE_WAKE_LOCK)

    fun setKeepAliveWakeLockEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_KEEP_ALIVE_WAKE_LOCK, enabled).apply()
    }

    fun isKeepAliveExcludeRecentsEnabled(): Boolean =
        preferences.getBoolean(PREF_KEEP_ALIVE_EXCLUDE_RECENTS, DEFAULT_KEEP_ALIVE_EXCLUDE_RECENTS)

    fun setKeepAliveExcludeRecentsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_KEEP_ALIVE_EXCLUDE_RECENTS, enabled).apply()
    }

    fun isKeepAliveShizukuEnabled(): Boolean =
        preferences.getBoolean(PREF_KEEP_ALIVE_SHIZUKU, DEFAULT_KEEP_ALIVE_SHIZUKU)

    fun setKeepAliveShizukuEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_KEEP_ALIVE_SHIZUKU, enabled).apply()
    }

    fun isKeepAliveRootEnabled(): Boolean =
        preferences.getBoolean(PREF_KEEP_ALIVE_ROOT, DEFAULT_KEEP_ALIVE_ROOT)

    fun setKeepAliveRootEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PREF_KEEP_ALIVE_ROOT, enabled).apply()
    }

    companion object {
        const val PREF_INPUT_METHOD = "audioInputMethod"
        const val ARRAY_INPUT_METHOD_VOICE = "voiceActivity"
        const val ARRAY_INPUT_METHOD_PTT = "ptt"
        const val ARRAY_INPUT_METHOD_CONTINUOUS = "continuous"
        @JvmField
        val ARRAY_INPUT_METHODS: Set<String> = setOf(
            ARRAY_INPUT_METHOD_VOICE,
            ARRAY_INPUT_METHOD_PTT,
            ARRAY_INPUT_METHOD_CONTINUOUS,
        )

        const val PREF_THRESHOLD = "vadThreshold"
        const val DEFAULT_THRESHOLD = 50

        const val PREF_PUSH_KEY = "talkKey"
        const val DEFAULT_PUSH_KEY = -1

        const val PREF_HOT_CORNER_KEY = "hotCorner"
        const val ARRAY_HOT_CORNER_NONE = "none"
        const val ARRAY_HOT_CORNER_TOP_LEFT = "topLeft"
        const val ARRAY_HOT_CORNER_BOTTOM_LEFT = "bottomLeft"
        const val ARRAY_HOT_CORNER_TOP_RIGHT = "topRight"
        const val ARRAY_HOT_CORNER_BOTTOM_RIGHT = "bottomRight"
        const val DEFAULT_HOT_CORNER = ARRAY_HOT_CORNER_NONE

        const val PREF_PUSH_BUTTON_HIDE_KEY = "hidePtt"
        const val DEFAULT_PUSH_BUTTON_HIDE = false

        const val PREF_PTT_TOGGLE = "togglePtt"
        const val DEFAULT_PTT_TOGGLE = false

        const val PREF_INPUT_RATE = "input_quality"
        const val DEFAULT_RATE = "48000"

        const val PREF_INPUT_QUALITY = "input_bitrate"
        const val DEFAULT_INPUT_QUALITY = 40000

        const val PREF_AMPLITUDE_BOOST = "inputVolume"
        const val DEFAULT_AMPLITUDE_BOOST = 100

        const val PREF_CHAT_NOTIFY = "chatNotify"
        const val DEFAULT_CHAT_NOTIFY = true

        const val PREF_USE_TTS = "useTts"
        const val DEFAULT_USE_TTS = true

        const val PREF_SHORT_TTS_MESSAGES = "shortTtsMessages"
        const val DEFAULT_SHORT_TTS_MESSAGES = false

        const val PREF_AUTO_RECONNECT = "autoReconnect"
        const val DEFAULT_AUTO_RECONNECT = true

        const val PREF_THEME = "theme"
        const val DEFAULT_THEME = "system"

        const val PREF_LANGUAGE = "language"
        const val DEFAULT_LANGUAGE = "system"

        const val PREF_PTT_BUTTON_HEIGHT = "pttButtonHeight"
        const val DEFAULT_PTT_BUTTON_HEIGHT = 150

        const val PREF_CERT_ID = "certificateId"

        const val PREF_DEFAULT_USERNAME = "defaultUsername"
        const val DEFAULT_DEFAULT_USERNAME = "Mumla_User"

        const val PREF_FORCE_TCP = "forceTcp"
        const val DEFAULT_FORCE_TCP = false

        const val PREF_USE_TOR = "useTor"
        const val DEFAULT_USE_TOR = false

        const val PREF_DISABLE_OPUS = "disableOpus"
        const val DEFAULT_DISABLE_OPUS = false

        const val PREF_MUTED = "muted"
        const val DEFAULT_MUTED = false

        const val PREF_DEAFENED = "deafened"
        const val DEFAULT_DEAFENED = false

        const val PREF_FIRST_RUN = "firstRun"
        const val DEFAULT_FIRST_RUN = true

        const val PREF_LOAD_IMAGES = "load_images"
        const val DEFAULT_LOAD_IMAGES = true

        const val PREF_FRAMES_PER_PACKET = "audio_per_packet"
        const val DEFAULT_FRAMES_PER_PACKET = "2"

        const val PREF_HALF_DUPLEX = "half_duplex"
        const val DEFAULT_HALF_DUPLEX = false

        const val PREF_HANDSET_MODE = "handset_mode"
        const val DEFAULT_HANDSET_MODE = false

        const val PREF_PTT_SOUND = "ptt_sound"
        const val DEFAULT_PTT_SOUND = false

        const val PREF_PREPROCESSOR_ENABLED = "preprocessor_enabled"
        const val DEFAULT_PREPROCESSOR_ENABLED = true

        const val PREF_ECHO_CANCELLATION_METHOD = "echo_cancellation_method"
        const val DEFAULT_ECHO_CANCELLATION_METHOD = "none"

        const val PREF_STAY_AWAKE = "stay_awake"
        const val DEFAULT_STAY_AWAKE = false

        const val PREF_SHOW_USER_COUNT = "show_user_count"
        const val DEFAULT_SHOW_USER_COUNT = false

        const val PREF_START_UP_IN_PINNED_MODE = "startUpInPinnedMode"
        const val DEFAULT_START_UP_IN_PINNED_MODE = false

        const val PREF_KEEP_ALIVE_SILENT_AUDIO = "keep_alive_silent_audio"
        const val DEFAULT_KEEP_ALIVE_SILENT_AUDIO = false

        const val PREF_KEEP_ALIVE_WAKE_LOCK = "keep_alive_wake_lock"
        const val DEFAULT_KEEP_ALIVE_WAKE_LOCK = false

        const val PREF_KEEP_ALIVE_EXCLUDE_RECENTS = "keep_alive_exclude_recents"
        const val DEFAULT_KEEP_ALIVE_EXCLUDE_RECENTS = false

        const val PREF_KEEP_ALIVE_SHIZUKU = "keep_alive_shizuku"
        const val DEFAULT_KEEP_ALIVE_SHIZUKU = false

        const val PREF_KEEP_ALIVE_ROOT = "keep_alive_root"
        const val DEFAULT_KEEP_ALIVE_ROOT = false

        @Volatile
        private var instance: Settings? = null

        @JvmStatic
        fun getInstance(context: Context): Settings =
            instance ?: synchronized(this) {
                instance ?: Settings(context).also { instance = it }
            }
    }
}
