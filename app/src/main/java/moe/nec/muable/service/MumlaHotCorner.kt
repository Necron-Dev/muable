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
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import moe.nec.muable.R

/**
 * Programmatic HarmonyOS-styled edge hot corner trigger for Push-to-Talk.
 */
@SuppressLint("ClickableViewAccessibility")
class MumlaHotCorner(
    private val context: Context,
    gravity: Int,
    private val listener: MumlaHotCornerListener,
) : View.OnTouchListener {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density
    private val idleColor = 0x440A59F7
    private val activeColor = 0xCC0A59F7.toInt()

    private val indicatorView: View
    private val containerView: FrameLayout
    private val params: WindowManager.LayoutParams
    private var shown = false

    init {
        val widthPx = (8 * density).toInt()
        val heightPx = (84 * density).toInt()

        indicatorView = View(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(idleColor)
            }
            layoutParams = FrameLayout.LayoutParams(widthPx, heightPx)
        }
        containerView = FrameLayout(context).apply {
            addView(indicatorView)
            setOnTouchListener(this@MumlaHotCorner)
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
        }
    }

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        return when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                (indicatorView.background as? GradientDrawable)?.setColor(activeColor)
                listener.onHotCornerDown()
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                (indicatorView.background as? GradientDrawable)?.setColor(idleColor)
                listener.onHotCornerUp()
                true
            }
            else -> false
        }
    }

    fun setShown(shouldShow: Boolean) {
        if (shouldShow == shown) return
        if (shouldShow) {
            if (!Settings.canDrawOverlays(context)) {
                val showSetting = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(showSetting)
                Toast.makeText(context, R.string.grant_perm_draw_over_apps, Toast.LENGTH_LONG).show()
                return
            }
            windowManager.addView(containerView, params)
        } else {
            runCatching { windowManager.removeView(containerView) }
        }
        shown = shouldShow
    }

    fun isShown(): Boolean = shown

    fun setGravity(gravity: Int) {
        params.gravity = gravity
        if (shown) {
            windowManager.updateViewLayout(containerView, params)
        }
    }

    fun getGravity(): Int = params.gravity

    interface MumlaHotCornerListener {
        fun onHotCornerDown()
        fun onHotCornerUp()
    }
}
