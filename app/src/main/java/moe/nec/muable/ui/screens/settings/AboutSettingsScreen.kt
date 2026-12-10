/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import moe.nec.muable.BuildConfig
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyCard
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.theme.HarmonyTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun AboutSettingsContent(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    val versionSummary = remember {
        buildString {
            append("${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
            when (BuildConfig.FLAVOR) {
                "foss" -> append("\nFOSS flavor")
                "beta" -> {
                    val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    append("\nBeta flavor • ${df.format(Date(BuildConfig.TIMESTAMP))} UTC")
                }
            }
        }
    }

    val openUrl = { url: String ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val projectLink = stringResource(R.string.project_link)
    val ackLink = stringResource(R.string.acknowledgements_link)
    val gplLink = stringResource(R.string.license_gplv3_link)
    val apacheLink = stringResource(R.string.license_apache2_link)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HarmonyCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_mumla),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(72.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = typography.titleMedium,
                    color = colors.fontPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.copyright),
                    style = typography.bodySmall,
                    color = colors.fontSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        HarmonyGroupedSection {
            HarmonyListRow(
                title = stringResource(R.string.version),
                subtitle = versionSummary,
                leadingIcon = Icons.Rounded.Info,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.app_name),
                subtitle = projectLink,
                leadingIcon = Icons.Rounded.Public,
                showChevron = true,
                onClick = { openUrl(projectLink) },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.acknowledgements),
                subtitle = stringResource(R.string.acknowledgementsSum),
                leadingIcon = Icons.Rounded.Group,
                showChevron = true,
                onClick = { openUrl(ackLink) },
            )
        }

        HarmonyGroupedSection(title = stringResource(R.string.licenses)) {
            HarmonyListRow(
                title = stringResource(R.string.license_gplv3),
                leadingIcon = Icons.Rounded.Description,
                showChevron = true,
                onClick = { openUrl(gplLink) },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.license_apache2),
                leadingIcon = Icons.Rounded.Code,
                showChevron = true,
                onClick = { openUrl(apacheLink) },
            )
        }

        Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
    }
}
