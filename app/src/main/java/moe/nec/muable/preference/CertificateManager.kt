/*
 * Copyright (C) 2016 Andrew Comminos <andrew@comminos.com>
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.preference

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.spongycastle.jce.provider.BouncyCastleProvider
import se.lublin.humla.net.HumlaCertificateGenerator
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.db.DatabaseCertificate
import moe.nec.muable.db.MumlaDatabase
import moe.nec.muable.db.MumlaSQLiteDatabase
import moe.nec.muable.util.MumlaTrustStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.KeyStore
import java.security.cert.CertificateException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface CertificateImportResult {
    data class Success(val certificate: DatabaseCertificate) : CertificateImportResult
    data class PasswordRequired(val fileName: String, val rawBytes: ByteArray) : CertificateImportResult
    data class Error(val messageRes: Int) : CertificateImportResult
}

object CertificateManager {
    private const val DATE_FORMAT = "yyyy-MM-dd-HH-mm-ss"

    suspend fun generateCertificate(
        context: Context,
        database: MumlaDatabase? = null,
        setAsDefault: Boolean = true,
    ): DatabaseCertificate? = withContext(Dispatchers.IO) {
        runCatching {
            val baos = ByteArrayOutputStream()
            HumlaCertificateGenerator.generateCertificate(baos)
            val dateFormat = SimpleDateFormat(DATE_FORMAT, Locale.getDefault())
            val fileName = context.getString(R.string.certificate_export_format, dateFormat.format(Date()))
            val ownsDb = database == null
            val db = database ?: MumlaSQLiteDatabase(context)
            try {
                val created = db.addCertificate(fileName, baos.toByteArray())
                if (setAsDefault) {
                    Settings.getInstance(context).setDefaultCertificateId(created.id)
                }
                created
            } finally {
                if (ownsDb) db.close()
            }
        }.getOrNull()
    }

    suspend fun importCertificateFromUri(
        context: Context,
        uri: Uri,
        password: CharArray = CharArray(0),
        database: MumlaDatabase? = null,
    ): CertificateImportResult = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext CertificateImportResult.Error(R.string.invalid_certificate)

        importCertificateBytes(context, displayName, rawBytes, password, database)
    }

    suspend fun importCertificateBytes(
        context: Context,
        fileName: String,
        rawBytes: ByteArray,
        password: CharArray,
        database: MumlaDatabase? = null,
    ): CertificateImportResult = withContext(Dispatchers.IO) {
        val keyStore = try {
            KeyStore.getInstance("PKCS12", BouncyCastleProvider()).apply {
                load(ByteArrayInputStream(rawBytes), password)
            }
        } catch (_: CertificateException) {
            return@withContext CertificateImportResult.PasswordRequired(fileName, rawBytes)
        } catch (_: Exception) {
            return@withContext CertificateImportResult.Error(R.string.invalid_certificate)
        }

        val normalizedBytes = try {
            ByteArrayOutputStream().use { out ->
                keyStore.store(out, CharArray(0))
                out.toByteArray()
            }
        } catch (_: Exception) {
            return@withContext CertificateImportResult.Error(R.string.certificate_load_failed)
        }

        val ownsDb = database == null
        val db = database ?: MumlaSQLiteDatabase(context)
        try {
            val saved = db.addCertificate(fileName, normalizedBytes)
            CertificateImportResult.Success(saved)
        } finally {
            if (ownsDb) db.close()
        }
    }

    suspend fun exportCertificateToUri(
        context: Context,
        certificateId: Long,
        uri: Uri,
        database: MumlaDatabase? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        val ownsDb = database == null
        val db = database ?: MumlaSQLiteDatabase(context)
        try {
            val data = db.getCertificateData(certificateId) ?: return@withContext false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(data)
                out.flush()
                true
            } ?: false
        } catch (_: Exception) {
            false
        } finally {
            if (ownsDb) db.close()
        }
    }

    fun clearTrustedServerCertificates(context: Context) {
        MumlaTrustStore.clearTrustStore(context)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)
                if (!name.isNullOrBlank()) return name
            }
        }
        return "${UUID.randomUUID()}.p12"
    }
}
