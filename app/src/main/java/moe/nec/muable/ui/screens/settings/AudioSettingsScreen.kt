/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.settings

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.audiofx.AcousticEchoCanceler
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.theme.HarmonyTheme

@Composable
fun AudioSettingsContent(
    state: SettingsState,
    settings: Settings,
    modifier: Modifier = Modifier,
) {
    var activePicker by remember { mutableStateOf<AudioPickerType?>(null) }
    var showKeyCaptureDialog by remember { mutableStateOf(false) }

    var volumeDraft by remember(state.amplitudeBoost) { mutableFloatStateOf(state.amplitudeBoost.toFloat()) }
    var vadDraft by remember(state.vadThreshold) { mutableFloatStateOf(state.vadThreshold.toFloat()) }
    var bitrateDraft by remember(state.inputQuality) { mutableFloatStateOf((state.inputQuality / 1000).toFloat()) }

    val inputMethodLabel = when (state.inputMethod) {
        Settings.ARRAY_INPUT_METHOD_PTT -> stringResource(R.string.inputMethodPtt)
        Settings.ARRAY_INPUT_METHOD_CONTINUOUS -> stringResource(R.string.inputMethodContinuous)
        else -> stringResource(R.string.inputMethodVoice)
    }

    val hotCornerLabel = when (state.hotCorner) {
        Settings.ARRAY_HOT_CORNER_TOP_LEFT -> stringResource(R.string.hot_corner_top_left)
        Settings.ARRAY_HOT_CORNER_BOTTOM_LEFT -> stringResource(R.string.hot_corner_bottom_left)
        Settings.ARRAY_HOT_CORNER_TOP_RIGHT -> stringResource(R.string.hot_corner_top_right)
        Settings.ARRAY_HOT_CORNER_BOTTOM_RIGHT -> stringResource(R.string.hot_corner_bottom_right)
        else -> stringResource(R.string.hot_corner_none)
    }

    val echoAvailable = remember { AcousticEchoCanceler.isAvailable() }
    val echoLabel = if (state.echoCancellationMethod == "system" && echoAvailable) {
        stringResource(R.string.echoCancellationSystem)
    } else {
        stringResource(R.string.echoCancellationDisabled)
    }

    val pttKeyLabel = remember(state.pushToTalkKey) {
        formatKeyCodeLabel(state.pushToTalkKey)
    } ?: stringResource(R.string.no_ptt_key)

    val isVad = state.inputMethod == Settings.ARRAY_INPUT_METHOD_VOICE
    val isPtt = state.inputMethod == Settings.ARRAY_INPUT_METHOD_PTT

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HarmonyGroupedSection(title = stringResource(R.string.audio)) {
            HarmonyListRow(
                title = stringResource(R.string.audioInputMethod),
                subtitle = stringResource(R.string.audioInputMethodSum),
                valueText = inputMethodLabel,
                leadingIcon = Icons.Rounded.Mic,
                showChevron = true,
                onClick = { activePicker = AudioPickerType.INPUT_METHOD },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.handsetMode),
                subtitle = stringResource(R.string.handsetModeSum),
                checked = state.handsetMode,
                onCheckedChange = { settings.setHandsetMode(it) },
                leadingIcon = Icons.Rounded.PhoneInTalk,
            )
            HarmonyDivider(startIndent = 16.dp)
            HarmonySliderRow(
                title = stringResource(R.string.audioInputVolume),
                subtitle = stringResource(R.string.audioInputVolumeSum),
                valueText = "${volumeDraft.toInt()}%",
                value = volumeDraft,
                valueRange = 0f..200f,
                onValueChange = { volumeDraft = it },
                onValueChangeFinished = { settings.setAmplitudeBoostPercent(volumeDraft.toInt()) },
            )
        }

        HarmonyGroupedSection(title = stringResource(R.string.voiceActivitySettings)) {
            HarmonySliderRow(
                title = stringResource(R.string.detectionThreshold),
                subtitle = stringResource(R.string.detectionThresholdSum),
                valueText = "${vadDraft.toInt()}%",
                value = vadDraft,
                valueRange = 0f..100f,
                enabled = isVad,
                onValueChange = { vadDraft = it },
                onValueChangeFinished = { settings.setDetectionThresholdPercent(vadDraft.toInt()) },
            )
        }

        HarmonyGroupedSection(title = stringResource(R.string.pttSettings)) {
            HarmonyListRow(
                title = stringResource(R.string.pttKey),
                subtitle = stringResource(R.string.pttKeySum),
                valueText = pttKeyLabel,
                leadingIcon = Icons.Rounded.Keyboard,
                showChevron = true,
                enabled = isPtt,
                onClick = { showKeyCaptureDialog = true },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.hotCorner),
                subtitle = stringResource(R.string.hotCornerSum),
                valueText = hotCornerLabel,
                leadingIcon = Icons.Rounded.TouchApp,
                showChevron = true,
                enabled = isPtt,
                onClick = { activePicker = AudioPickerType.HOT_CORNER },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.pttSound),
                subtitle = stringResource(R.string.pttSoundSum),
                checked = state.pttSound,
                onCheckedChange = { settings.setPttSoundEnabled(it) },
                leadingIcon = Icons.Rounded.VolumeUp,
                enabled = isPtt,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.hidePtt),
                subtitle = stringResource(R.string.hidePttSum),
                checked = state.hidePushToTalkButton,
                onCheckedChange = { settings.setPushToTalkButtonHidden(it) },
                leadingIcon = Icons.Rounded.VisibilityOff,
                enabled = isPtt,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.togglePtt),
                subtitle = stringResource(R.string.togglePttSum),
                checked = state.togglePushToTalk,
                onCheckedChange = { settings.setPushToTalkToggle(it) },
                leadingIcon = Icons.Rounded.RecordVoiceOver,
                enabled = isPtt,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.halfDuplex),
                subtitle = stringResource(R.string.halfDuplexSum),
                checked = state.halfDuplex,
                onCheckedChange = { settings.setHalfDuplex(it) },
                leadingIcon = Icons.Rounded.Hearing,
                enabled = isPtt,
            )
        }

        HarmonyGroupedSection(title = stringResource(R.string.advancedAudio)) {
            HarmonyListRow(
                title = stringResource(R.string.audioSampleRate),
                subtitle = stringResource(R.string.audioSampleRateSum),
                valueText = "${state.inputSampleRate} Hz",
                leadingIcon = Icons.Rounded.GraphicEq,
                showChevron = true,
                onClick = { activePicker = AudioPickerType.SAMPLE_RATE },
            )
            HarmonyDivider(startIndent = 16.dp)
            HarmonySliderRow(
                title = stringResource(R.string.inputQuality),
                subtitle = stringResource(R.string.inputQualitySum),
                valueText = "${bitrateDraft.toInt()} kbps",
                value = bitrateDraft,
                valueRange = 8f..96f,
                onValueChange = { bitrateDraft = it },
                onValueChangeFinished = { settings.setInputQuality(bitrateDraft.toInt() * 1000) },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.audio_per_packet),
                subtitle = stringResource(R.string.audio_per_packet_sum),
                valueText = "${state.framesPerPacket * 10} ms",
                leadingIcon = Icons.Rounded.Audiotrack,
                showChevron = true,
                onClick = { activePicker = AudioPickerType.FRAMES_PER_PACKET },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.preprocessor_enabled),
                subtitle = stringResource(R.string.preprocessor_enabled_sum),
                checked = state.preprocessorEnabled,
                onCheckedChange = { settings.setPreprocessorEnabled(it) },
                leadingIcon = Icons.Rounded.Tune,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.echoCancellationMethod),
                subtitle = stringResource(R.string.echoCancellationMethodSum),
                valueText = echoLabel,
                leadingIcon = Icons.Rounded.NoiseAware,
                showChevron = true,
                onClick = { activePicker = AudioPickerType.ECHO_CANCELLATION },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.disableOpus),
                subtitle = stringResource(R.string.disableOpusSum),
                checked = state.disableOpus,
                onCheckedChange = { settings.setOpusDisabled(it) },
                leadingIcon = Icons.Rounded.HighQuality,
            )
        }

        Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
    }

    when (activePicker) {
        AudioPickerType.INPUT_METHOD -> HarmonySingleChoiceSheet(
            title = stringResource(R.string.audioInputMethod),
            options = listOf(
                PickerOption(Settings.ARRAY_INPUT_METHOD_VOICE, stringResource(R.string.inputMethodVoice)),
                PickerOption(Settings.ARRAY_INPUT_METHOD_PTT, stringResource(R.string.inputMethodPtt)),
                PickerOption(Settings.ARRAY_INPUT_METHOD_CONTINUOUS, stringResource(R.string.inputMethodContinuous)),
            ),
            selectedValue = state.inputMethod,
            onSelect = { settings.setInputMethod(it) },
            onDismiss = { activePicker = null },
        )
        AudioPickerType.HOT_CORNER -> HarmonySingleChoiceSheet(
            title = stringResource(R.string.hotCorner),
            options = listOf(
                PickerOption(Settings.ARRAY_HOT_CORNER_NONE, stringResource(R.string.hot_corner_none)),
                PickerOption(Settings.ARRAY_HOT_CORNER_TOP_LEFT, stringResource(R.string.hot_corner_top_left)),
                PickerOption(Settings.ARRAY_HOT_CORNER_BOTTOM_LEFT, stringResource(R.string.hot_corner_bottom_left)),
                PickerOption(Settings.ARRAY_HOT_CORNER_TOP_RIGHT, stringResource(R.string.hot_corner_top_right)),
                PickerOption(Settings.ARRAY_HOT_CORNER_BOTTOM_RIGHT, stringResource(R.string.hot_corner_bottom_right)),
            ),
            selectedValue = state.hotCorner,
            onSelect = { settings.setHotCorner(it) },
            onDismiss = { activePicker = null },
        )
        AudioPickerType.SAMPLE_RATE -> {
            val rates = listOf(48000, 44100, 16000, 8000)
            val options = rates.map { hz ->
                val supported = AudioRecord.getMinBufferSize(
                    hz,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ) > 0
                PickerOption(
                    value = hz.toString(),
                    label = "${hz}Hz" + if (supported) "" else " (unsupported)",
                )
            }
            HarmonySingleChoiceSheet(
                title = stringResource(R.string.audioSampleRate),
                options = options,
                selectedValue = state.inputSampleRate.toString(),
                onSelect = { it.toIntOrNull()?.let(settings::setInputSampleRate) },
                onDismiss = { activePicker = null },
            )
        }
        AudioPickerType.FRAMES_PER_PACKET -> HarmonySingleChoiceSheet(
            title = stringResource(R.string.audio_per_packet),
            options = listOf(
                PickerOption("1", "10ms"),
                PickerOption("2", "20ms"),
                PickerOption("4", "40ms"),
                PickerOption("6", "60ms"),
            ),
            selectedValue = state.framesPerPacket.toString(),
            onSelect = { it.toIntOrNull()?.let(settings::setFramesPerPacket) },
            onDismiss = { activePicker = null },
        )
        AudioPickerType.ECHO_CANCELLATION -> {
            val options = buildList {
                add(PickerOption("none", stringResource(R.string.echoCancellationDisabled)))
                if (echoAvailable) {
                    add(PickerOption("system", stringResource(R.string.echoCancellationSystem)))
                }
            }
            HarmonySingleChoiceSheet(
                title = stringResource(R.string.echoCancellationMethod),
                options = options,
                selectedValue = state.echoCancellationMethod,
                onSelect = { settings.setEchoCancellationMethod(it) },
                onDismiss = { activePicker = null },
            )
        }
        null -> Unit
    }

    if (showKeyCaptureDialog) {
        KeyCaptureDialog(
            initialKeyCode = state.pushToTalkKey,
            onDismiss = { showKeyCaptureDialog = false },
            onReset = {
                settings.setPushToTalkKey(-1)
                showKeyCaptureDialog = false
            },
            onSave = { code ->
                settings.setPushToTalkKey(code)
                showKeyCaptureDialog = false
            },
        )
    }
}

@Composable
private fun KeyCaptureDialog(
    initialKeyCode: Int,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    var capturedKey by remember { mutableIntStateOf(initialKeyCode) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    HarmonyDialog(
        title = stringResource(R.string.pttKey),
        onDismiss = onDismiss,
        buttons = {
            HarmonySecondaryButton(
                text = stringResource(R.string.reset_key),
                onClick = onReset,
                modifier = Modifier.weight(1f),
            )
            HarmonyPrimaryButton(
                text = stringResource(R.string.save),
                onClick = { onSave(capturedKey) },
                modifier = Modifier.weight(1f),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        val nativeCode = keyEvent.nativeKeyEvent.keyCode
                        if (nativeCode != KeyEvent.KEYCODE_BACK) {
                            capturedKey = nativeCode
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.pressKey),
                style = typography.bodyMedium,
                color = colors.fontPrimary,
            )
            Text(
                text = stringResource(R.string.pressKeyInfo),
                style = typography.bodySmall,
                color = colors.fontSecondary,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(HarmonyTheme.shapes.lg)
                    .background(colors.compBackgroundSecondary)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formatKeyCodeLabel(capturedKey) ?: stringResource(R.string.no_ptt_key),
                    style = typography.titleSmall,
                    color = colors.brand,
                )
            }
        }
    }
}

private fun formatKeyCodeLabel(keyCode: Int): String? {
    if (keyCode <= 0) return null
    val raw = KeyEvent.keyCodeToString(keyCode)
    return raw.removePrefix("KEYCODE_")
}

private enum class AudioPickerType {
    INPUT_METHOD,
    HOT_CORNER,
    SAMPLE_RATE,
    FRAMES_PER_PACKET,
    ECHO_CANCELLATION,
}
