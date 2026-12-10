/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

import android.os.Process
import androidx.annotation.Keep
import kotlin.system.exitProcess

@Keep
class ShizukuKeepAliveService : IKeepAliveUserService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun applyKeepAlive(packageName: String, pid: Int): String {
        if (!PACKAGE_REGEX.matches(packageName)) {
            return "ERR:invalid_package"
        }
        val commands = mutableListOf(
            "dumpsys deviceidle whitelist +$packageName",
            "cmd appops set $packageName RUN_IN_BACKGROUND allow",
            "cmd appops set $packageName RUN_ANY_IN_BACKGROUND allow",
            "cmd appops set $packageName WAKE_LOCK allow",
            "cmd appops set $packageName START_FOREGROUND allow",
            "am set-standby-bucket $packageName active",
        )
        if (Process.myUid() == 0 && pid > 0) {
            commands.add("echo -900 > /proc/$pid/oom_score_adj")
        }

        var succeeded = 0
        for (cmd in commands) {
            val ok = runCatching {
                val proc = ProcessBuilder("sh", "-c", cmd)
                    .redirectErrorStream(true)
                    .start()
                proc.inputStream.bufferedReader().use { it.readText() }
                proc.waitFor() == 0
            }.getOrDefault(false)
            if (ok) succeeded++
        }
        return "OK:$succeeded/${commands.size} (uid=${Process.myUid()})"
    }

    companion object {
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
    }
}
