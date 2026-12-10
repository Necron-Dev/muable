/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.app

import android.app.SearchManager
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import se.lublin.humla.model.Server
import moe.nec.muable.R
import moe.nec.muable.channel.ChannelSearchProvider
import moe.nec.muable.ui.screens.MumlaApp
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ChannelTreeNode
import moe.nec.muable.ui.viewmodel.MumlaViewModel
import moe.nec.muable.ui.viewmodel.TopDestination
import moe.nec.muable.util.MumbleUriParser
import java.net.MalformedURLException

class MumlaActivity : AppCompatActivity() {

    private val viewModel: MumlaViewModel by viewModels()
    private var pendingUriServer by mutableStateOf<Server?>(null)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        viewModel.onPermissionsResult(result)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        viewModel.registerPermissionRequester { permissions ->
            permissionLauncher.launch(permissions.toTypedArray())
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.settingsState.collect { st ->
                    volumeControlStream = if (viewModel.settings.isHandsetMode()) {
                        AudioManager.STREAM_VOICE_CALL
                    } else {
                        AudioManager.STREAM_MUSIC
                    }
                    if (st.stayAwake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    runCatching {
                        val am = getSystemService(ACTIVITY_SERVICE) as? android.app.ActivityManager
                        am?.appTasks?.forEach { it.setExcludeFromRecents(st.keepAliveExcludeRecents) }
                    }
                }
            }
        }

        handleIntent(intent)

        if (savedInstanceState == null && viewModel.settings.isFirstRun()) {
            viewModel.showFirstRunCertificatePrompt()
        }

        setContent {
            val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
            HarmonyTheme(themeMode = settingsState.theme) {
                MumlaApp(
                    viewModel = viewModel,
                    pendingUriServer = pendingUriServer,
                    onDismissPendingUriServer = { pendingUriServer = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.bindToService(this)
        moe.nec.muable.service.KeepAliveManager.getInstance(this).ensureKeepAliveServiceRunning(this)
    }

    override fun onPause() {
        super.onPause()
        viewModel.resetPttIfHolding()
        viewModel.unbindFromService(this)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val pttKey = viewModel.settings.getPushToTalkKey()
        if (pttKey > 0 && keyCode == pttKey) {
            if (event == null || event.repeatCount == 0) {
                viewModel.onPttDown()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val pttKey = viewModel.settings.getPushToTalkKey()
        if (pttKey > 0 && keyCode == pttKey) {
            viewModel.onPttUp()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.hasExtra(EXTRA_DRAWER_FRAGMENT)) {
            val drawerItem = intent.getIntExtra(EXTRA_DRAWER_FRAGMENT, -1)
            if (drawerItem == DRAWER_ITEM_SERVER) {
                viewModel.selectTab(TopDestination.CHANNEL)
            }
        }

        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val rawUrl = intent.dataString ?: return
                try {
                    val parsed = MumbleUriParser.parse(rawUrl)
                    pendingUriServer = parsed.toServer(name = parsed.host)
                } catch (_: MalformedURLException) {
                    Toast.makeText(this, R.string.mumble_url_parse_failed, Toast.LENGTH_LONG).show()
                }
            }

            Intent.ACTION_SEARCH -> {
                val extraType = intent.getStringExtra(SearchManager.EXTRA_DATA_KEY)
                val targetId = intent.dataString?.toIntOrNull()
                    ?: intent.data?.lastPathSegment?.toIntOrNull()
                val query = intent.getStringExtra(SearchManager.QUERY)
                when {
                    extraType == ChannelSearchProvider.INTENT_DATA_CHANNEL && targetId != null -> {
                        viewModel.selectTab(TopDestination.CHANNEL)
                        viewModel.joinChannel(targetId)
                    }
                    extraType == ChannelSearchProvider.INTENT_DATA_USER && targetId != null -> {
                        viewModel.selectTab(TopDestination.CHANNEL)
                        val userChannel = viewModel.uiState.value.channelNodes
                            .filterIsInstance<ChannelTreeNode.UserNode>()
                            .firstOrNull { it.user.session == targetId }
                            ?.user
                            ?.channelId
                        if (userChannel != null) {
                            viewModel.joinChannel(userChannel)
                        }
                    }
                    !query.isNullOrBlank() -> {
                        viewModel.selectTab(TopDestination.CHANNEL)
                        viewModel.setChannelSearchQuery(query)
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_DRAWER_FRAGMENT = "drawer_fragment"
        const val DRAWER_ITEM_SERVER = 1
    }
}
