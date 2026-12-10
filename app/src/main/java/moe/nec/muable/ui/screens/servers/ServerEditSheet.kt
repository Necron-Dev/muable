/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import se.lublin.humla.model.Server
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.components.HarmonyTextField

enum class ServerEditMode {
    ADD,
    EDIT,
    QUICK_CONNECT,
}

@Composable
fun ServerEditSheet(
    mode: ServerEditMode,
    initialServer: Server?,
    defaultUsername: String,
    onDismiss: () -> Unit,
    onSubmit: (Server) -> Unit,
) {
    val ignoreTitle = mode == ServerEditMode.QUICK_CONNECT
    var name by remember(initialServer) { mutableStateOf(initialServer?.name.orEmpty()) }
    var host by remember(initialServer) { mutableStateOf(initialServer?.host.orEmpty()) }
    var portText by remember(initialServer) {
        mutableStateOf(
            if (initialServer != null && initialServer.port != 0) initialServer.port.toString() else "",
        )
    }
    var username by remember(initialServer) { mutableStateOf(initialServer?.username.orEmpty()) }
    var password by remember(initialServer) { mutableStateOf(initialServer?.password.orEmpty()) }

    var hostError by remember { mutableStateOf<String?>(null) }
    var portError by remember { mutableStateOf<String?>(null) }

    val invalidHostMsg = stringResource(R.string.invalid_host)
    val invalidPortMsg = stringResource(R.string.invalid_port_range)

    val title = when (mode) {
        ServerEditMode.ADD -> stringResource(R.string.add)
        ServerEditMode.EDIT -> stringResource(R.string.edit)
        ServerEditMode.QUICK_CONNECT -> stringResource(R.string.quickConnect)
    }
    val actionLabel = when (mode) {
        ServerEditMode.ADD -> stringResource(R.string.add)
        ServerEditMode.EDIT -> stringResource(R.string.save)
        ServerEditMode.QUICK_CONNECT -> stringResource(R.string.connect)
    }

    HarmonyBottomSheet(
        title = title,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!ignoreTitle) {
                HarmonyTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.server_label),
                    placeholder = "Mumble Server",
                )
            }
            HarmonyTextField(
                value = host,
                onValueChange = {
                    host = it
                    hostError = null
                },
                label = stringResource(R.string.server_host),
                placeholder = "example.com",
                error = hostError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            HarmonyTextField(
                value = portText,
                onValueChange = {
                    portText = it
                    portError = null
                },
                label = stringResource(R.string.server_port),
                placeholder = "64738",
                error = portError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            HarmonyTextField(
                value = username,
                onValueChange = { username = it },
                label = stringResource(R.string.server_username),
                placeholder = defaultUsername,
            )
            HarmonyTextField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(R.string.server_password),
                isPassword = true,
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                HarmonyPrimaryButton(
                    text = actionLabel,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val trimmedHost = host.trim()
                        if (trimmedHost.isEmpty()) {
                            hostError = invalidHostMsg
                            return@HarmonyPrimaryButton
                        }
                        val trimmedPort = portText.trim()
                        val port = if (trimmedPort.isEmpty()) {
                            0
                        } else {
                            val parsed = trimmedPort.toIntOrNull()
                            if (parsed == null || parsed !in 1..65535) {
                                portError = invalidPortMsg
                                return@HarmonyPrimaryButton
                            }
                            parsed
                        }
                        val finalUser = username.trim().ifEmpty { defaultUsername }
                        val server = Server(
                            initialServer?.id ?: -1L,
                            name.trim(),
                            trimmedHost,
                            port,
                            finalUser,
                            password,
                        )
                        onSubmit(server)
                    },
                )
            }
        }
    }
}
