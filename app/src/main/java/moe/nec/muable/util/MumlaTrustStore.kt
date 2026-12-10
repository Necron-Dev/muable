/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.util

import android.content.Context
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore

object MumlaTrustStore {
    private const val STORE_FILE = "mumla-store.bks"
    const val TRUST_STORE_PASSWORD = ""
    const val TRUST_STORE_FORMAT = "BKS"

    fun getTrustStore(context: Context): KeyStore {
        val store = KeyStore.getInstance(TRUST_STORE_FORMAT)
        try {
            context.openFileInput(STORE_FILE).use { fis ->
                store.load(fis, TRUST_STORE_PASSWORD.toCharArray())
            }
        } catch (_: FileNotFoundException) {
            store.load(null, null)
        }
        return store
    }

    fun saveTrustStore(context: Context, store: KeyStore) {
        context.openFileOutput(STORE_FILE, Context.MODE_PRIVATE).use { fos ->
            store.store(fos, TRUST_STORE_PASSWORD.toCharArray())
        }
    }

    fun clearTrustStore(context: Context) {
        context.deleteFile(STORE_FILE)
    }

    fun getTrustStorePath(context: Context): String? {
        val trustPath = File(context.filesDir, STORE_FILE)
        return if (trustPath.exists()) trustPath.absolutePath else null
    }
}
