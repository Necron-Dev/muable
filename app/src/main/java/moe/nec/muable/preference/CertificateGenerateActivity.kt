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
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.theme.HarmonyTheme

class CertificateGenerateActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = Settings.getInstance(this)

        setContent {
            HarmonyTheme(themeMode = settings.getTheme()) {
                val colors = HarmonyTheme.colors
                HarmonyDialog(
                    title = stringResource(R.string.generate),
                    onDismiss = {},
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = colors.brand,
                            strokeWidth = 3.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.generateCertProgress),
                            style = HarmonyTheme.typography.bodyMedium,
                            color = colors.fontPrimary,
                        )
                    }
                }
            }
        }

        lifecycleScope.launch {
            val created = CertificateManager.generateCertificate(this@CertificateGenerateActivity)
            if (created != null) {
                Toast.makeText(
                    this@CertificateGenerateActivity,
                    getString(R.string.generateCertSuccess, created.name),
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                Toast.makeText(
                    this@CertificateGenerateActivity,
                    R.string.generateCertFailure,
                    Toast.LENGTH_LONG,
                ).show()
            }
            finish()
        }
    }
}
