/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.preference

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.nec.muable.ui.screens.dialogs.ConnectionDialogs
import moe.nec.muable.ui.screens.settings.SettingsCategory
import moe.nec.muable.ui.screens.settings.SettingsScreen
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.MumlaViewModel

class SettingsActivity : AppCompatActivity() {

    private val viewModel: MumlaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val initialCategory = when (intent?.action) {
            ACTION_PREFS_GENERAL -> SettingsCategory.GENERAL
            ACTION_PREFS_AUTHENTICATION -> SettingsCategory.AUTHENTICATION
            ACTION_PREFS_AUDIO -> SettingsCategory.AUDIO
            ACTION_PREFS_KEEP_ALIVE -> SettingsCategory.KEEP_ALIVE
            ACTION_PREFS_APPEARANCE -> SettingsCategory.APPEARANCE
            ACTION_PREFS_ABOUT -> SettingsCategory.ABOUT
            else -> null
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            LaunchedEffect(uiState.toastMessage) {
                val msg = uiState.toastMessage ?: return@LaunchedEffect
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                viewModel.clearToast()
            }

            HarmonyTheme(themeMode = settingsState.theme) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(
                        settingsState = settingsState,
                        settings = viewModel.settings,
                        certificates = uiState.certificates,
                        isGeneratingCert = uiState.isGeneratingCert,
                        isExpandedWidth = maxWidth >= 600.dp,
                        initialCategory = initialCategory,
                        onGenerateCertificate = viewModel::generateCertificate,
                        onImportCertificate = { uri -> viewModel.importCertificate(uri) },
                        onExportCertificate = viewModel::exportCertificate,
                        onDeleteCertificate = viewModel::deleteCertificate,
                        onClearTrustedServers = viewModel::clearTrustedServerCertificates,
                    )
                }

                ConnectionDialogs(
                    connection = uiState.connection,
                    activeDialog = uiState.activeDialog,
                    onDismissDialog = viewModel::dismissDialog,
                    onTrustCertificate = viewModel::trustCertificate,
                    onConfirmSwitchServer = viewModel::confirmSwitchServer,
                    onDisconnect = viewModel::disconnect,
                    onConfirmFirstRunGenerateCert = viewModel::confirmFirstRunGenerateCert,
                    onSkipFirstRunCert = viewModel::skipFirstRunCert,
                    onSubmitCertPassword = viewModel::retryImportCertificateWithPassword,
                    onCancelConnectingOrReconnect = viewModel::cancelConnectingOrReconnect,
                    onDismissConnectionError = viewModel::dismissConnectionError,
                    onRetryWithPassword = viewModel::retryWithPassword,
                )
            }
        }
    }

    companion object {
        const val ACTION_PREFS_GENERAL = "moe.nec.muable.app.PREFS_GENERAL"
        const val ACTION_PREFS_AUTHENTICATION = "moe.nec.muable.app.PREFS_AUTHENTICATION"
        const val ACTION_PREFS_AUDIO = "moe.nec.muable.app.PREFS_AUDIO"
        const val ACTION_PREFS_KEEP_ALIVE = "moe.nec.muable.app.PREFS_KEEP_ALIVE"
        const val ACTION_PREFS_APPEARANCE = "moe.nec.muable.app.PREFS_APPEARANCE"
        const val ACTION_PREFS_ABOUT = "moe.nec.muable.app.PREFS_ABOUT"
    }
}
