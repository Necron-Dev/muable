/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.channel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyCard
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyIconButton
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonyTextField
import moe.nec.muable.ui.theme.HarmonyTheme

@Composable
fun AccessTokensSheet(
    serverId: Long,
    serverName: String,
    tokens: List<String>,
    onLoadTokens: (Long) -> Unit,
    onAddToken: (Long, String) -> Unit,
    onRemoveToken: (Long, String) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(serverId) {
        onLoadTokens(serverId)
    }

    val colors = HarmonyTheme.colors
    var draft by remember { mutableStateOf("") }

    HarmonyBottomSheet(
        title = stringResource(R.string.drawer_tokens),
        subtitle = serverName,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                HarmonyTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = stringResource(R.string.accessAdd),
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank()) {
                                onAddToken(serverId, draft)
                                draft = ""
                            }
                        },
                    ),
                )
                Spacer(modifier = Modifier.width(8.dp))
                HarmonyIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add),
                    enabled = draft.isNotBlank(),
                    containerColor = colors.brand,
                    tint = colors.onBrand,
                    onClick = {
                        if (draft.isNotBlank()) {
                            onAddToken(serverId, draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            HarmonyCard {
                if (tokens.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.empty_access_tokens),
                            style = HarmonyTheme.typography.bodyMedium,
                            color = colors.fontTertiary,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                    ) {
                        items(tokens) { token ->
                            HarmonyListRow(
                                title = token,
                                leadingIcon = Icons.Rounded.Key,
                                trailingContent = {
                                    HarmonyIconButton(
                                        icon = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = colors.alert,
                                        containerColor = colors.alertContainer,
                                        onClick = { onRemoveToken(serverId, token) },
                                    )
                                },
                            )
                            HarmonyDivider(startIndent = 64.dp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
