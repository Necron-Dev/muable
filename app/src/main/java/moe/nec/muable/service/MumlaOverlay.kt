/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.core.content.ContextCompat
import se.lublin.humla.model.IChannel
import se.lublin.humla.model.IUser
import se.lublin.humla.model.TalkState
import se.lublin.humla.util.HumlaObserver
import moe.nec.muable.R
import moe.nec.muable.Settings

/**
 * Programmatic HarmonyOS-styled floating channel overlay window.
 */
@SuppressLint("ClickableViewAccessibility")
class MumlaOverlay(private val service: MumlaService) {

    private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = service.resources.displayMetrics.density
    private val isDark = (service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

    private val surfaceBg = if (isDark) 0xF0191A1C.toInt() else 0xF2FFFFFF.toInt()
    private val strokeColor = if (isDark) 0x1FFFFFFF else 0x14000000
    private val textPrimary = if (isDark) 0xE6FFFFFF.toInt() else 0xE6000000.toInt()
    private val textSecondary = if (isDark) 0x99FFFFFF.toInt() else 0x99000000.toInt()
    private val brandColor = if (isDark) 0xFF317AF7.toInt() else 0xFF0A59F7.toInt()
    private val confirmColor = if (isDark) 0xFF5BA854.toInt() else 0xFF64BB5C.toInt()
    private val alertColor = if (isDark) 0xFFD94838.toInt() else 0xFFE84026.toInt()
    private val indigoColor = if (isDark) 0xFF6D62FA.toInt() else 0xFF564AF7.toInt()

    private val listView: ListView
    private val talkButton: TextView
    private val rootView: FrameLayout
    private val overlayParams: WindowManager.LayoutParams
    private var channelAdapter: OverlayUserAdapter? = null
    private var shown = false

    private val observer = object : HumlaObserver() {
        override fun onUserTalkStateUpdated(user: IUser) {
            channelAdapter?.notifyDataSetChanged()
        }

        override fun onUserStateUpdated(user: IUser) {
            if (user.channel != null && user.channel == service.sessionChannel) {
                channelAdapter?.notifyDataSetChanged()
            }
        }

        override fun onUserJoinedChannel(user: IUser, newChannel: IChannel, oldChannel: IChannel) {
            val selfSession = runCatching { service.sessionId }.getOrNull() ?: return
            if (user.session == selfSession) {
                channelAdapter?.setChannel(service.sessionChannel)
            } else if (newChannel.id == service.sessionChannel?.id ||
                oldChannel.id == service.sessionChannel?.id
            ) {
                channelAdapter?.notifyDataSetChanged()
            }
        }
    }

    init {
        val dp = { v: Int -> (v * density).toInt() }

        val cardBg = GradientDrawable().apply {
            cornerRadius = 20f * density
            setColor(surfaceBg)
            setStroke(dp(1), strokeColor)
        }

        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }

        val header = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(10), dp(8))
        }

        val titleView = TextView(service).apply {
            text = service.getString(R.string.app_name)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        talkButton = TextView(service).apply {
            text = service.getString(R.string.ptt)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(brandColor)
            }
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        service.onTalkKeyDown()
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        service.onTalkKeyUp()
                        true
                    }
                    else -> false
                }
            }
        }

        val closeButton = ImageView(service).apply {
            setImageResource(R.drawable.ic_action_delete_light)
            setColorFilter(textSecondary)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { hide() }
        }

        header.addView(titleView)
        header.addView(talkButton)
        header.addView(closeButton, LinearLayout.LayoutParams(dp(28), dp(28)))

        val divider = View(service).apply {
            setBackgroundColor(strokeColor)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (0.5f * density).toInt().coerceAtLeast(1),
            )
        }

        listView = ListView(service).apply {
            this.divider = null
            dividerHeight = 0
            setPadding(dp(10), dp(6), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }

        card.addView(header)
        card.addView(divider)
        card.addView(listView)

        val resizeHandle = View(service).apply {
            background = GradientDrawable().apply {
                cornerRadius = 4f * density
                setColor(textSecondary)
            }
            alpha = 0.45f
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(0, 0, dp(6), dp(6))
            }
        }

        rootView = FrameLayout(service).apply {
            addView(card)
            addView(resizeHandle)
        }

        overlayParams = WindowManager.LayoutParams(
            dp(DEFAULT_WIDTH),
            dp(DEFAULT_HEIGHT),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(96)
        }

        titleView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0f
            private var initialY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                return when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = event.rawX - overlayParams.x
                        initialY = event.rawY - overlayParams.y
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        overlayParams.x = (event.rawX - initialX).toInt()
                        overlayParams.y = (event.rawY - initialY).toInt()
                        windowManager.updateViewLayout(rootView, overlayParams)
                        true
                    }
                    else -> false
                }
            }
        })

        resizeHandle.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0f
            private var initialY = 0f
            private var initialW = 0f
            private var initialH = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                return when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = event.rawX
                        initialY = event.rawY
                        initialW = rootView.width.toFloat()
                        initialH = rootView.height.toFloat()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        overlayParams.width = (initialW + (event.rawX - initialX)).toInt().coerceAtLeast(dp(150))
                        overlayParams.height = (initialH + (event.rawY - initialY)).toInt().coerceAtLeast(dp(140))
                        windowManager.updateViewLayout(rootView, overlayParams)
                        true
                    }
                    else -> false
                }
            }
        })

        val settings = Settings.getInstance(service)
        setPushToTalkShown(settings.getInputMethod() == Settings.ARRAY_INPUT_METHOD_PTT)
    }

    fun refresh() {
        channelAdapter?.notifyDataSetChanged()
    }

    fun isShown(): Boolean = shown

    fun show() {
        if (shown || !service.isConnected) return
        val channel = runCatching { service.sessionChannel }.getOrNull() ?: return
        shown = true
        channelAdapter = OverlayUserAdapter(channel)
        listView.adapter = channelAdapter
        service.registerObserver(observer)
        windowManager.addView(rootView, overlayParams)
    }

    fun hide() {
        if (!shown) return
        shown = false
        service.unregisterObserver(observer)
        listView.adapter = null
        runCatching { windowManager.removeView(rootView) }
    }

    fun setPushToTalkShown(showPtt: Boolean) {
        talkButton.visibility = if (showPtt) View.VISIBLE else View.GONE
    }

    private inner class OverlayUserAdapter(private var channel: IChannel) : BaseAdapter() {
        fun setChannel(newChannel: IChannel?) {
            if (newChannel != null) {
                channel = newChannel
                notifyDataSetChanged()
            }
        }

        override fun getCount(): Int = channel.users.size
        override fun getItem(position: Int): IUser = channel.users[position]
        override fun getItemId(position: Int): Long = channel.users[position].session.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val dp = { v: Int -> (v * density).toInt() }
            val row = (convertView as? LinearLayout) ?: LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(5), dp(4), dp(5))
                addView(
                    View(service).apply { tag = "dot" },
                    LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(8) },
                )
                addView(
                    TextView(service).apply {
                        tag = "name"
                        setTextColor(textPrimary)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        isSingleLine = true
                        ellipsize = TextUtils.TruncateAt.END
                    },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
                )
            }

            val user = getItem(position)
            val dot = row.findViewWithTag<View>("dot")
            val name = row.findViewWithTag<TextView>("name")
            name.text = user.name

            val isTalking = user.talkState == TalkState.TALKING ||
                user.talkState == TalkState.SHOUTING ||
                user.talkState == TalkState.WHISPERING
            val isSelf = runCatching { user.session == service.sessionId }.getOrDefault(false)
            val isSelfDeafened = user.isSelfDeafened || (isSelf && service.isLocalDeafened())
            val dotColor = when {
                isTalking -> confirmColor
                isSelfDeafened || user.isSelfMuted -> alertColor
                user.isDeafened || user.isMuted || user.isSuppressed -> indigoColor
                else -> textSecondary
            }
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(dotColor)
            }
            return row
        }
    }

    companion object {
        const val DEFAULT_WIDTH = 216
        const val DEFAULT_HEIGHT = 248
    }
}
