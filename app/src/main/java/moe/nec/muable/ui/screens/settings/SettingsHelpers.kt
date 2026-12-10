/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonySlider
import moe.nec.muable.ui.components.HarmonySwitch
import moe.nec.muable.ui.theme.HarmonyTheme

@Composable
fun HarmonySwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = HarmonyTheme.colors.brand,
    leadingIconBackground: Color = HarmonyTheme.colors.brandContainer,
    enabled: Boolean = true,
) {
    HarmonyListRow(
        title = title,
        subtitle = subtitle,
        leadingIcon = leadingIcon,
        leadingIconTint = leadingIconTint,
        leadingIconBackground = leadingIconBackground,
        enabled = enabled,
        trailingContent = {
            HarmonySwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        },
        onClick = { if (enabled) onCheckedChange(!checked) },
    )
}

@Composable
fun HarmonySliderRow(
    title: String,
    subtitle: String? = null,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = typography.bodyLarge,
                    color = if (enabled) colors.fontPrimary else colors.fontTertiary,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = typography.bodySmall,
                        color = colors.fontSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Text(
                text = valueText,
                style = typography.subtitleSmall,
                color = if (enabled) colors.brand else colors.fontTertiary,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        HarmonySlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
        )
    }
}

data class PickerOption(
    val value: String,
    val label: String,
    val subtitle: String? = null,
)

@Composable
fun HarmonySingleChoiceSheet(
    title: String,
    options: List<PickerOption>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = HarmonyTheme.colors
    HarmonyBottomSheet(
        title = title,
        onDismiss = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
        ) {
            itemsIndexed(options) { idx, option ->
                val isSelected = option.value == selectedValue
                HarmonyListRow(
                    title = option.label,
                    subtitle = option.subtitle,
                    trailingContent = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.brand,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        onSelect(option.value)
                        onDismiss()
                    },
                )
                if (idx < options.lastIndex) {
                    HarmonyDivider()
                }
            }
        }
    }
}
