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
import androidx.appcompat.app.AppCompatActivity
import moe.nec.muable.R

class ServerCertificateClearActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CertificateManager.clearTrustedServerCertificates(this)
        Toast.makeText(this, R.string.trust_cleared, Toast.LENGTH_SHORT).show()
        finish()
    }
}
