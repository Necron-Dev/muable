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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.db.DatabaseCertificate
import moe.nec.muable.db.MumlaSQLiteDatabase
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.theme.HarmonyTheme

class CertificateExportActivity : AppCompatActivity() {

    private var selectedCert: DatabaseCertificate? = null

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-pkcs12"),
    ) { uri ->
        val cert = selectedCert
        if (uri == null || cert == null) {
            finish()
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            val ok = CertificateManager.exportCertificateToUri(this@CertificateExportActivity, cert.id, uri)
            if (ok) {
                Toast.makeText(
                    this@CertificateExportActivity,
                    getString(R.string.export_success, uri.lastPathSegment ?: cert.name),
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                Toast.makeText(
                    this@CertificateExportActivity,
                    R.string.error_writing_to_storage,
                    Toast.LENGTH_LONG,
                ).show()
            }
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = Settings.getInstance(this)
        val db = MumlaSQLiteDatabase(this).apply { open() }
        val certificates = try {
            db.getCertificates()
        } finally {
            db.close()
        }

        setContent {
            HarmonyTheme(themeMode = settings.getTheme()) {
                HarmonyDialog(
                    title = stringResource(R.string.pref_export_certificate_title),
                    onDismiss = { finish() },
                    buttons = {
                        HarmonySecondaryButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                ) {
                    if (certificates.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_certificate),
                            style = HarmonyTheme.typography.bodyMedium,
                            color = HarmonyTheme.colors.fontSecondary,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            certificates.forEachIndexed { idx, cert ->
                                if (idx > 0) HarmonyDivider()
                                HarmonyListRow(
                                    title = cert.name,
                                    leadingIcon = Icons.Rounded.VerifiedUser,
                                    onClick = {
                                        selectedCert = cert
                                        createDocumentLauncher.launch(cert.name)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
