/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsConstantsTest {

    @Test
    fun `shared preference keys match upstream mumla constants`() {
        assertEquals("audioInputMethod", Settings.PREF_INPUT_METHOD)
        assertEquals("voiceActivity", Settings.ARRAY_INPUT_METHOD_VOICE)
        assertEquals("ptt", Settings.ARRAY_INPUT_METHOD_PTT)
        assertEquals("continuous", Settings.ARRAY_INPUT_METHOD_CONTINUOUS)
        assertEquals("vadThreshold", Settings.PREF_THRESHOLD)
        assertEquals("talkKey", Settings.PREF_PUSH_KEY)
        assertEquals("hotCorner", Settings.PREF_HOT_CORNER_KEY)
        assertEquals("hidePtt", Settings.PREF_PUSH_BUTTON_HIDE_KEY)
        assertEquals("togglePtt", Settings.PREF_PTT_TOGGLE)
        assertEquals("theme", Settings.PREF_THEME)
        assertEquals("language", Settings.PREF_LANGUAGE)
        assertEquals("pttButtonHeight", Settings.PREF_PTT_BUTTON_HEIGHT)
        assertEquals("certificateId", Settings.PREF_CERT_ID)
        assertEquals("defaultUsername", Settings.PREF_DEFAULT_USERNAME)
        assertEquals("forceTcp", Settings.PREF_FORCE_TCP)
        assertEquals("useTor", Settings.PREF_USE_TOR)
        assertEquals("disableOpus", Settings.PREF_DISABLE_OPUS)
        assertEquals("firstRun", Settings.PREF_FIRST_RUN)
        assertEquals("stay_awake", Settings.PREF_STAY_AWAKE)
        assertEquals("keep_alive_silent_audio", Settings.PREF_KEEP_ALIVE_SILENT_AUDIO)
        assertEquals("keep_alive_wake_lock", Settings.PREF_KEEP_ALIVE_WAKE_LOCK)
        assertEquals("keep_alive_exclude_recents", Settings.PREF_KEEP_ALIVE_EXCLUDE_RECENTS)
        assertEquals("keep_alive_shizuku", Settings.PREF_KEEP_ALIVE_SHIZUKU)
        assertEquals("keep_alive_root", Settings.PREF_KEEP_ALIVE_ROOT)
    }

    @Test
    fun `default values preserve expected upstream behavior`() {
        assertEquals(50, Settings.DEFAULT_THRESHOLD)
        assertEquals(-1, Settings.DEFAULT_PUSH_KEY)
        assertEquals("none", Settings.DEFAULT_HOT_CORNER)
        assertEquals("48000", Settings.DEFAULT_RATE)
        assertEquals(40000, Settings.DEFAULT_INPUT_QUALITY)
        assertEquals(150, Settings.DEFAULT_PTT_BUTTON_HEIGHT)
        assertEquals("system", Settings.DEFAULT_THEME)
        assertEquals("system", Settings.DEFAULT_LANGUAGE)
        assertEquals("Mumla_User", Settings.DEFAULT_DEFAULT_USERNAME)
        assertTrue(Settings.DEFAULT_CHAT_NOTIFY)
        assertTrue(Settings.DEFAULT_AUTO_RECONNECT)
        assertTrue(Settings.DEFAULT_LOAD_IMAGES)
        assertTrue(Settings.DEFAULT_PREPROCESSOR_ENABLED)
        assertFalse(Settings.DEFAULT_FORCE_TCP)
        assertFalse(Settings.DEFAULT_USE_TOR)
        assertFalse(Settings.DEFAULT_KEEP_ALIVE_SILENT_AUDIO)
        assertFalse(Settings.DEFAULT_KEEP_ALIVE_WAKE_LOCK)
        assertFalse(Settings.DEFAULT_KEEP_ALIVE_EXCLUDE_RECENTS)
        assertFalse(Settings.DEFAULT_KEEP_ALIVE_SHIZUKU)
        assertFalse(Settings.DEFAULT_KEEP_ALIVE_ROOT)
    }
}
