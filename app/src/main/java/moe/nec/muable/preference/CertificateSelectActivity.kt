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
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.db.MumlaSQLiteDatabase
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.theme.HarmonyTheme

class CertificateSelectActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = Settings.getInstance(this)
        val db = MumlaSQLiteDatabase(this).apply { open() }
        val certificates = try {
            db.getCertificates()
        } finally {
            db.close()
        }
        val activeCertId = settings.getDefaultCertificate()

        setContent {
            HarmonyTheme(themeMode = settings.getTheme()) {
                val colors = HarmonyTheme.colors
                HarmonyDialog(
                    title = stringResource(R.string.certificates),
                    onDismiss = { finish() },
                    buttons = {
                        HarmonySecondaryButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        HarmonyListRow(
                            title = stringResource(R.string.no_certificate),
                            trailingContent = {
                                if (activeCertId < 0) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand)
                                }
                            },
                            onClick = {
                                settings.setDefaultCertificateId(-1L)
                                finish()
                            },
                        )
                        certificates.forEach { cert ->
                            HarmonyDivider()
                            HarmonyListRow(
                                title = cert.name,
                                leadingIcon = Icons.Rounded.VerifiedUser,
                                trailingContent = {
                                    if (cert.id == activeCertId) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand)
                                    }
                                },
                                onClick = {
                                    settings.setDefaultCertificateId(cert.id)
                                    finish()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
