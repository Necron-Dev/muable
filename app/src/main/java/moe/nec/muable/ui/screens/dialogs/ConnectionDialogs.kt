/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import se.lublin.humla.model.Server
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyDestructiveButton
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.components.HarmonyTextField
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.AppDialogState
import moe.nec.muable.ui.viewmodel.ConnectionUiState
import java.security.cert.X509Certificate

@Composable
fun ConnectionDialogs(
    connection: ConnectionUiState,
    activeDialog: AppDialogState?,
    onDismissDialog: () -> Unit,
    onTrustCertificate: (Server, X509Certificate) -> Unit,
    onConfirmSwitchServer: (Server) -> Unit,
    onDisconnect: () -> Unit,
    onConfirmFirstRunGenerateCert: () -> Unit,
    onSkipFirstRunCert: () -> Unit,
    onSubmitCertPassword: (String, ByteArray, String) -> Unit,
    onCancelConnectingOrReconnect: () -> Unit,
    onDismissConnectionError: () -> Unit,
    onRetryWithPassword: (Server, String) -> Unit,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    if (activeDialog != null) {
        when (activeDialog) {
            is AppDialogState.UntrustedCertificate -> {
                HarmonyDialog(
                    title = stringResource(R.string.untrusted_certificate),
                    onDismiss = onDismissDialog,
                    buttons = {
                        HarmonySecondaryButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = onDismissDialog,
                            modifier = Modifier.weight(1f),
                        )
                        HarmonyPrimaryButton(
                            text = stringResource(R.string.allow),
                            onClick = { onTrustCertificate(activeDialog.server, activeDialog.certificate) },
                            modifier = Modifier.weight(1f),
                        )
                    },
                ) {
                    val info = stringResource(
                        R.string.certificate_info,
                        activeDialog.subject,
                        activeDialog.validFrom,
                        activeDialog.validTo,
                        activeDialog.sha1,
                        activeDialog.sha256,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .clip(HarmonyTheme.shapes.md)
                            .background(colors.compBackgroundSecondary)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(
                            text = info,
                            style = typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.fontPrimary,
                        )
                    }
                }
            }

            is AppDialogState.PermissionDenied -> {
                HarmonyDialog(
                    title = stringResource(R.string.perm_denied),
                    onDismiss = onDismissDialog,
                    buttons = {
                        HarmonyPrimaryButton(
                            text = stringResource(android.R.string.ok),
                            onClick = onDismissDialog,
                            modifier = Modifier.weight(1f),
                        )
                    },
                ) {
                    Text(
                        text = activeDialog.reason,
                        style = typography.bodyMedium,
                        color = colors.fontSecondary,
                    )
                }
            }

            is AppDialogState.ReconnectConfirm -> {
                HarmonyDialog(
                    title = stringResource(R.string.reconnect),
                    onDismiss = onDismissDialog,
                    buttons = {
                        HarmonySecondaryButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = onDismissDialog,
                            modifier = Modifier.weight(1f),
                        )
                        HarmonyPrimaryButton(
                            text = stringResource(R.string.reconnect),
                            onClick = { onConfirmSwitchServer(activeDialog.targetServer) },
                            modifier = Modifier.weight(1f),
                        )
                    },
                ) {
                    Text(
                        text = stringResource(R.string.reconnect_dialog_message),
                        style = typography.bodyMedium,
                        color = colors.fontSecondary,
                    )
                }
            }

            is AppDialogState.DisconnectConfirm -> {
                HarmonyDialog(
                    title = stringResource(R.string.disconnect),
                    onDismiss = onDismissDialog,
                    buttons = {
                        HarmonySecondaryButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = onDismissDialog,
                            modifier = Modifier.weight(1f),
                        )
                        HarmonyDestructiveButton(
                            text = stringResource(R.string.disconnect),
                            onClick = {
                                onDismissDialog()
                                onDisconnect()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    },
                ) {
                    Text(
                        text = stringResource(R.string.disconnectSure, activeDialog.serverName),
                        style = typography.bodyMedium,
                        color = colors.fontSecondary,
                    )
                }
            }

            is AppDialogState.Notice -> {
                HarmonyDialog(
                    title = activeDialog.title,
                    onDismiss = onDismissDialog,
                    buttons = {
                        HarmonyPrimaryButton(
                            text = stringResource(android.R.string.ok),
                            onClick = onDismissDialog,
                            modifier = Modifier.weight(1f),
                        )
                    },
                ) {
                    Text(
                        text = activeDialog.message,
                        style = typography.bodyMedium,
                        color = colors.fontSecondary,
                    )
                }
            }

            AppDialogState.FirstRunCertificate -> {
                HarmonyDialog(
                    title = stringResource(R.string.first_run_generate_certificate_title),
                    onDismiss = onSkipFirstRunCert,
                    buttons = {
                        HarmonySecondaryButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = onSkipFirstRunCert,
                            modifier = Modifier.weight(1f),
                        )
                        HarmonyPrimaryButton(
                            text = stringResource(R.string.generate),
                            onClick = onConfirmFirstRunGenerateCert,
                            modifier = Modifier.weight(1f),
                        )
                    },
                ) {
                    Text(
                        text = stringResource(R.string.first_run_generate_certificate),
                        style = typography.bodyMedium,
                        color = colors.fontSecondary,
                    )
                }
            }

            is AppDialogState.CertPasswordPrompt -> {
                var password by remember(activeDialog.fileName) { mutableStateOf("") }
                HarmonyDialog(
                    title = stringResource(R.string.decrypt_certificate),
                    onDismiss = onDismissDialog,
                    buttons = {
                        HarmonySecondaryButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = onDismissDialog,
                            modifier = Modifier.weight(1f),
                        )
                        HarmonyPrimaryButton(
                            text = stringResource(android.R.string.ok),
                            onClick = {
                                onSubmitCertPassword(
                                    activeDialog.fileName,
                                    activeDialog.rawBytes,
                                    password,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    },
                ) {
                    Text(
                        text = activeDialog.fileName,
                        style = typography.bodySmall,
                        color = colors.fontSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HarmonyTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = stringResource(R.string.password),
                        isPassword = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                onSubmitCertPassword(
                                    activeDialog.fileName,
                                    activeDialog.rawBytes,
                                    password,
                                )
                            },
                        ),
                    )
                }
            }
        }
        return
    }

    when (connection) {
        is ConnectionUiState.Connecting -> {
            HarmonyDialog(
                title = stringResource(R.string.connecting),
                onDismiss = onCancelConnectingOrReconnect,
                dismissOnClickOutside = false,
                buttons = {
                    HarmonySecondaryButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = onCancelConnectingOrReconnect,
                        modifier = Modifier.weight(1f),
                    )
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = colors.brand,
                        strokeWidth = 3.dp,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.connecting_to_server, connection.serverName),
                            style = typography.bodyMedium,
                            color = colors.fontPrimary,
                        )
                        if (connection.isTor) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tor",
                                style = typography.captionLarge,
                                color = colors.accentIndigo,
                            )
                        }
                    }
                }
            }
        }

        is ConnectionUiState.ConnectionError -> {
            var password by remember(connection.serverName, connection.isPasswordReject) {
                mutableStateOf("")
            }
            val server = connection.server
            HarmonyDialog(
                title = stringResource(R.string.connectionRefused),
                onDismiss = if (connection.isReconnecting) {
                    onCancelConnectingOrReconnect
                } else {
                    onDismissConnectionError
                },
                dismissOnClickOutside = !connection.isReconnecting,
                buttons = {
                    when {
                        connection.isReconnecting -> {
                            HarmonySecondaryButton(
                                text = stringResource(R.string.cancel_reconnect),
                                onClick = onCancelConnectingOrReconnect,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        connection.isPasswordReject && server != null -> {
                            HarmonySecondaryButton(
                                text = stringResource(R.string.close),
                                onClick = onDismissConnectionError,
                                modifier = Modifier.weight(1f),
                            )
                            HarmonyPrimaryButton(
                                text = stringResource(R.string.reconnect),
                                onClick = { onRetryWithPassword(server, password) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        else -> {
                            HarmonyPrimaryButton(
                                text = stringResource(android.R.string.ok),
                                onClick = onDismissConnectionError,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                },
            ) {
                if (connection.serverName.isNotBlank()) {
                    Text(
                        text = connection.serverName,
                        style = typography.subtitleSmall,
                        color = colors.fontPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = connection.message,
                    style = typography.bodyMedium,
                    color = colors.fontSecondary,
                )
                if (connection.isPasswordReject && server != null && !connection.isReconnecting) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HarmonyTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = stringResource(R.string.server_password),
                        isPassword = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = { onRetryWithPassword(server, password) },
                        ),
                    )
                }
            }
        }

        else -> Unit
    }
}
