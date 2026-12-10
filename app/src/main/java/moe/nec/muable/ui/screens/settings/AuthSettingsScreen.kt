/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.db.DatabaseCertificate
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyDestructiveButton
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.components.HarmonyIconButton
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.components.HarmonyTextField
import moe.nec.muable.ui.theme.HarmonyTheme

@Composable
fun AuthSettingsContent(
    state: SettingsState,
    settings: Settings,
    certificates: List<DatabaseCertificate>,
    isGeneratingCert: Boolean,
    onGenerateCertificate: () -> Unit,
    onImportCertificate: (Uri) -> Unit,
    onExportCertificate: (DatabaseCertificate, Uri) -> Unit,
    onDeleteCertificate: (Long) -> Unit,
    onClearTrustedServers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    var showSelectCertSheet by remember { mutableStateOf(false) }
    var showExportPickerSheet by remember { mutableStateOf(false) }
    var pendingExportCert by remember { mutableStateOf<DatabaseCertificate?>(null) }
    var showClearTrustDialog by remember { mutableStateOf(false) }
    var showUsernameDialog by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportCertificate(uri)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-pkcs12"),
    ) { uri ->
        val cert = pendingExportCert
        pendingExportCert = null
        if (uri != null && cert != null) {
            onExportCertificate(cert, uri)
        }
    }

    val activeCertName = certificates.firstOrNull { it.id == state.defaultCertificateId }?.name
        ?: stringResource(R.string.no_certificate)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HarmonyGroupedSection(title = stringResource(R.string.certificates)) {
            HarmonyListRow(
                title = stringResource(R.string.pref_certificate_title),
                subtitle = stringResource(R.string.pref_certificate_summary),
                valueText = activeCertName,
                leadingIcon = Icons.Rounded.Badge,
                showChevron = true,
                onClick = { showSelectCertSheet = true },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.certificateGenerate),
                subtitle = stringResource(R.string.certificateGenerateSum),
                leadingIcon = Icons.Rounded.AddCard,
                enabled = !isGeneratingCert,
                trailingContent = if (isGeneratingCert) {
                    { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else null,
                onClick = onGenerateCertificate,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.pref_import_certificate_title),
                subtitle = stringResource(R.string.pref_import_certificate_summary),
                leadingIcon = Icons.Rounded.Download,
                showChevron = true,
                onClick = { importLauncher.launch(arrayOf("*/*")) },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.pref_export_certificate_title),
                subtitle = stringResource(R.string.pref_export_certificate_summary),
                leadingIcon = Icons.Rounded.Upload,
                showChevron = true,
                enabled = certificates.isNotEmpty(),
                onClick = { showExportPickerSheet = true },
            )
        }

        HarmonyGroupedSection(title = stringResource(R.string.authentication)) {
            HarmonyListRow(
                title = stringResource(R.string.defaultUsername),
                subtitle = stringResource(R.string.defaultUsernameSum),
                valueText = state.defaultUsername,
                leadingIcon = Icons.Rounded.Person,
                showChevron = true,
                onClick = { showUsernameDialog = true },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.clearServerCertificates),
                subtitle = stringResource(R.string.clearServerCertificatesSum),
                leadingIcon = Icons.Rounded.VerifiedUser,
                destructive = true,
                onClick = { showClearTrustDialog = true },
            )
        }

        Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
    }

    if (showSelectCertSheet) {
        HarmonyBottomSheet(
            title = stringResource(R.string.pref_certificate_title),
            onDismiss = { showSelectCertSheet = false },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
            ) {
                item {
                    val selected = state.defaultCertificateId < 0
                    HarmonyListRow(
                        title = stringResource(R.string.no_certificate),
                        trailingContent = if (selected) {
                            { Icon(Icons.Rounded.Check, null, tint = colors.brand) }
                        } else null,
                        onClick = {
                            settings.disableCertificate()
                            showSelectCertSheet = false
                        },
                    )
                    HarmonyDivider()
                }
                items(certificates, key = { it.id }) { cert ->
                    val selected = state.defaultCertificateId == cert.id
                    HarmonyListRow(
                        title = cert.name,
                        trailingContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = colors.brand)
                                }
                                HarmonyIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.delete),
                                    containerColor = colors.alertContainer,
                                    tint = colors.alert,
                                    onClick = { onDeleteCertificate(cert.id) },
                                )
                            }
                        },
                        onClick = {
                            settings.setDefaultCertificateId(cert.id)
                            showSelectCertSheet = false
                        },
                    )
                    HarmonyDivider()
                }
            }
        }
    }

    if (showExportPickerSheet) {
        HarmonyBottomSheet(
            title = stringResource(R.string.pref_export_certificate_title),
            onDismiss = { showExportPickerSheet = false },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
            ) {
                items(certificates, key = { it.id }) { cert ->
                    HarmonyListRow(
                        title = cert.name,
                        leadingIcon = Icons.Rounded.Upload,
                        onClick = {
                            showExportPickerSheet = false
                            pendingExportCert = cert
                            exportLauncher.launch(cert.name)
                        },
                    )
                    HarmonyDivider()
                }
            }
        }
    }

    if (showClearTrustDialog) {
        HarmonyDialog(
            title = stringResource(R.string.clearServerCertificates),
            onDismiss = { showClearTrustDialog = false },
            buttons = {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { showClearTrustDialog = false },
                    modifier = Modifier.weight(1f),
                )
                HarmonyDestructiveButton(
                    text = stringResource(R.string.confirm),
                    onClick = {
                        showClearTrustDialog = false
                        onClearTrustedServers()
                    },
                    modifier = Modifier.weight(1f),
                )
            },
        ) {
            Text(
                text = stringResource(R.string.clearServerCertificatesSum),
                style = HarmonyTheme.typography.bodyMedium,
                color = colors.fontSecondary,
            )
        }
    }

    if (showUsernameDialog) {
        var draft by remember(state.defaultUsername) { mutableStateOf(state.defaultUsername) }
        HarmonyDialog(
            title = stringResource(R.string.defaultUsername),
            onDismiss = { showUsernameDialog = false },
            buttons = {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { showUsernameDialog = false },
                    modifier = Modifier.weight(1f),
                )
                HarmonyPrimaryButton(
                    text = stringResource(R.string.save),
                    onClick = {
                        val cleaned = draft.trim().ifEmpty { Settings.DEFAULT_DEFAULT_USERNAME }
                        settings.setDefaultUsername(cleaned)
                        showUsernameDialog = false
                    },
                    modifier = Modifier.weight(1f),
                )
            },
        ) {
            HarmonyTextField(
                value = draft,
                onValueChange = { draft = it },
                label = stringResource(R.string.server_username),
                placeholder = Settings.DEFAULT_DEFAULT_USERNAME,
            )
        }
    }
}
