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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.components.HarmonyTextField
import moe.nec.muable.ui.theme.HarmonyTheme

class CertificateImportActivity : AppCompatActivity() {

    private var passwordPromptState by mutableStateOf<CertificateImportResult.PasswordRequired?>(null)

    private val openDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) {
            finish()
            return@registerForActivityResult
        }
        lifecycleScope.launch {
            handleResult(CertificateManager.importCertificateFromUri(this@CertificateImportActivity, uri))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = Settings.getInstance(this)

        setContent {
            HarmonyTheme(themeMode = settings.getTheme()) {
                val prompt = passwordPromptState
                if (prompt != null) {
                    var password by remember(prompt.fileName) { mutableStateOf("") }
                    val submit = {
                        passwordPromptState = null
                        lifecycleScope.launch {
                            handleResult(
                                CertificateManager.importCertificateBytes(
                                    context = this@CertificateImportActivity,
                                    fileName = prompt.fileName,
                                    rawBytes = prompt.rawBytes,
                                    password = password.toCharArray(),
                                ),
                            )
                        }
                        Unit
                    }
                    HarmonyDialog(
                        title = stringResource(R.string.decrypt_certificate),
                        onDismiss = { finish() },
                        buttons = {
                            HarmonySecondaryButton(
                                text = stringResource(android.R.string.cancel),
                                onClick = { finish() },
                                modifier = Modifier.weight(1f),
                            )
                            HarmonyPrimaryButton(
                                text = stringResource(android.R.string.ok),
                                onClick = submit,
                                modifier = Modifier.weight(1f),
                            )
                        },
                    ) {
                        Text(
                            text = prompt.fileName,
                            style = HarmonyTheme.typography.bodySmall,
                            color = HarmonyTheme.colors.fontSecondary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        HarmonyTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = stringResource(R.string.password),
                            isPassword = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                        )
                    }
                }
            }
        }

        if (savedInstanceState == null) {
            openDocumentLauncher.launch(
                arrayOf("application/x-pkcs12", "application/octet-stream", "*/*"),
            )
        }
    }

    private fun handleResult(result: CertificateImportResult) {
        when (result) {
            is CertificateImportResult.Success -> {
                Toast.makeText(
                    this,
                    getString(R.string.certificate_import_success, result.certificate.name),
                    Toast.LENGTH_LONG,
                ).show()
                finish()
            }
            is CertificateImportResult.PasswordRequired -> {
                passwordPromptState = result
            }
            is CertificateImportResult.Error -> {
                Toast.makeText(this, result.messageRes, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
}
