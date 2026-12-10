/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import moe.nec.muable.BuildConfig
import moe.nec.muable.Settings
import rikka.shizuku.Shizuku
import java.io.File

enum class ShizukuState {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY,
}

enum class RootState {
    UNKNOWN,
    GRANTED,
    DENIED,
    UNAVAILABLE,
}

data class KeepAliveRuntimeStatus(
    val isSessionActive: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = false,
    val isSilentAudioRunning: Boolean = false,
    val isWakeLockHeld: Boolean = false,
    val shizukuState: ShizukuState = ShizukuState.NOT_INSTALLED,
    val shizukuUid: Int? = null,
    val shizukuLastResult: String? = null,
    val rootState: RootState = RootState.UNKNOWN,
    val rootOomGuardRunning: Boolean = false,
    val rootLastResult: String? = null,
)

class KeepAliveManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val settings = Settings.getInstance(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(KeepAliveRuntimeStatus())
    val status: StateFlow<KeepAliveRuntimeStatus> = _status.asStateFlow()

    @Volatile
    private var isSessionActive = false

    private val audioLock = Any()
    private var silentTrack: AudioTrack? = null
    private var silentAudioJob: Job? = null

    private val wakeLockMutex = Any()
    private var cpuWakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private val shizukuLock = Any()
    private var shizukuService: IKeepAliveUserService? = null
    private var shizukuBinding = false
    private var pendingShizukuApply = false
    private var shizukuPeriodicJob: Job? = null

    private val rootLock = Any()
    private var rootOomProcess: java.lang.Process? = null

    private val shizukuUserServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, ShizukuKeepAliveService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("shizuku_keepalive")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val shizukuServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val bound = if (binder != null && binder.pingBinder()) {
                IKeepAliveUserService.Stub.asInterface(binder)
            } else {
                null
            }
            var shouldRunApply = false
            synchronized(shizukuLock) {
                shizukuBinding = false
                shizukuService = bound
                shouldRunApply = bound != null && (pendingShizukuApply || (isSessionActive && settings.isKeepAliveShizukuEnabled()))
                pendingShizukuApply = false
            }
            if (shouldRunApply && bound != null) {
                scope.launch { invokeShizukuApply(bound) }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            synchronized(shizukuLock) {
                shizukuBinding = false
                shizukuService = null
            }
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatuses()
        if (settings.isKeepAliveShizukuEnabled()) {
            applyShizukuKeepAlive()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        synchronized(shizukuLock) {
            shizukuBinding = false
            shizukuService = null
        }
        refreshStatuses()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            refreshStatuses()
            if (grantResult == PackageManager.PERMISSION_GRANTED && settings.isKeepAliveShizukuEnabled()) {
                applyShizukuKeepAlive()
            }
        }
    }

    init {
        runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceivedListener) }
        runCatching { Shizuku.addBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.addRequestPermissionResultListener(permissionResultListener) }
        refreshStatuses()
    }

    fun onSessionActiveChanged(active: Boolean) {
        val prev = isSessionActive
        isSessionActive = active
        _status.update { it.copy(isSessionActive = active) }
        syncWithSettings(applyPrivilegedNow = active && !prev)
    }

    fun syncWithSettings(applyPrivilegedNow: Boolean = false) {
        updateSilentAudio()
        updateWakeLocks()

        if (settings.isKeepAliveShizukuEnabled()) {
            startShizukuPeriodicJob()
            if (applyPrivilegedNow) {
                applyShizukuKeepAlive()
            }
        } else {
            stopShizukuPeriodicJob()
            unbindShizukuService()
        }

        if (settings.isKeepAliveRootEnabled()) {
            if (applyPrivilegedNow || !status.value.rootOomGuardRunning) {
                applyRootKeepAlive(startOomGuard = true)
            }
        } else {
            stopRootOomGuard()
        }

        refreshStatuses()
    }

    fun hasAnyKeepAliveEnabled(): Boolean =
        settings.isKeepAliveSilentAudioEnabled() ||
            settings.isKeepAliveWakeLockEnabled() ||
            settings.isKeepAliveShizukuEnabled() ||
            settings.isKeepAliveRootEnabled()

    fun ensureKeepAliveServiceRunning(context: Context) {
        if (!hasAnyKeepAliveEnabled()) return
        val intent = Intent(context, MumlaService::class.java).apply {
            action = MumlaService.ACTION_SYNC_KEEP_ALIVE
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                androidx.core.content.ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }

    fun refreshStatuses() {
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryIgnored = pm?.isIgnoringBatteryOptimizations(appContext.packageName) == true

        val shizukuState = probeShizukuState()
        val hasSuBinary = hasSuBinary()

        _status.update { current ->
            val nextRootState = when {
                current.rootState == RootState.GRANTED || current.rootState == RootState.DENIED -> current.rootState
                hasSuBinary -> RootState.UNKNOWN
                else -> RootState.UNAVAILABLE
            }
            current.copy(
                isSessionActive = isSessionActive,
                isBatteryOptimizationIgnored = batteryIgnored,
                shizukuState = shizukuState,
                rootState = nextRootState,
            )
        }
    }

    private fun probeShizukuState(): ShizukuState {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (binderAlive) {
            val granted = runCatching {
                !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            return if (granted) ShizukuState.READY else ShizukuState.PERMISSION_REQUIRED
        }
        val installed = runCatching {
            appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE_NAME, 0)
            true
        }.getOrDefault(false)
        return if (installed) ShizukuState.NOT_RUNNING else ShizukuState.NOT_INSTALLED
    }

    private fun hasSuBinary(): Boolean {
        if (SU_CANDIDATE_PATHS.any { File(it).canExecute() }) {
            return true
        }
        val pathDirs = System.getenv("PATH")?.split(':').orEmpty()
        return pathDirs.any { dir -> dir.isNotBlank() && File(dir, "su").canExecute() }
    }

    fun requestShizukuPermission(): Boolean {
        val state = probeShizukuState()
        refreshStatuses()
        if (state == ShizukuState.PERMISSION_REQUIRED) {
            return runCatching {
                if (!Shizuku.isPreV11() && !Shizuku.shouldShowRequestPermissionRationale()) {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                } else {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                }
                true
            }.getOrDefault(false)
        }
        return state == ShizukuState.READY
    }

    fun applyShizukuKeepAlive() {
        refreshStatuses()
        val shizukuState = probeShizukuState()
        if (shizukuState != ShizukuState.READY) {
            if (shizukuState == ShizukuState.PERMISSION_REQUIRED) {
                requestShizukuPermission()
            }
            return
        }

        val existing: IKeepAliveUserService?
        val shouldBind: Boolean
        synchronized(shizukuLock) {
            existing = shizukuService?.takeIf { it.asBinder().pingBinder() }
            if (existing == null) {
                pendingShizukuApply = true
                shouldBind = !shizukuBinding
                if (shouldBind) shizukuBinding = true
            } else {
                shouldBind = false
            }
        }

        if (existing != null) {
            scope.launch { invokeShizukuApply(existing) }
            return
        }
        if (shouldBind) {
            runCatching {
                Shizuku.bindUserService(shizukuUserServiceArgs, shizukuServiceConnection)
            }.onFailure { e ->
                synchronized(shizukuLock) {
                    shizukuBinding = false
                    pendingShizukuApply = false
                }
                _status.update { it.copy(shizukuLastResult = "ERR:${e.message ?: "bind"}") }
            }
        }
    }

    private fun invokeShizukuApply(service: IKeepAliveUserService) {
        val result = runCatching {
            val uid = service.uid
            val msg = service.applyKeepAlive(appContext.packageName, Process.myPid())
            uid to msg
        }
        result.onSuccess { (uid, msg) ->
            _status.update {
                it.copy(
                    shizukuState = ShizukuState.READY,
                    shizukuUid = uid,
                    shizukuLastResult = msg,
                )
            }
        }.onFailure { e ->
            synchronized(shizukuLock) {
                shizukuService = null
            }
            _status.update {
                it.copy(shizukuLastResult = "ERR:${e.message ?: "remote"}")
            }
        }
    }

    private fun startShizukuPeriodicJob() {
        synchronized(shizukuLock) {
            if (shizukuPeriodicJob?.isActive == true) return
            shizukuPeriodicJob = scope.launch {
                while (isActive && settings.isKeepAliveShizukuEnabled()) {
                    delay(SHIZUKU_REAPPLY_INTERVAL_MS)
                    if (settings.isKeepAliveShizukuEnabled()) {
                        applyShizukuKeepAlive()
                    }
                }
            }
        }
    }

    private fun stopShizukuPeriodicJob() {
        synchronized(shizukuLock) {
            shizukuPeriodicJob?.cancel()
            shizukuPeriodicJob = null
        }
    }

    private fun unbindShizukuService() {
        val hadConnection: Boolean
        synchronized(shizukuLock) {
            pendingShizukuApply = false
            hadConnection = shizukuService != null || shizukuBinding
            shizukuService = null
            shizukuBinding = false
        }
        if (hadConnection) {
            runCatching { Shizuku.unbindUserService(shizukuUserServiceArgs, shizukuServiceConnection, true) }
        }
    }

    fun applyRootKeepAlive(startOomGuard: Boolean = settings.isKeepAliveRootEnabled()) {
        scope.launch {
            val pkg = appContext.packageName
            if (!PACKAGE_REGEX.matches(pkg)) return@launch
            val pid = Process.myPid()

            val script = """
                if [ "${'$'}(id -u)" != "0" ]; then
                    exit 13
                fi
                ok=0
                dumpsys deviceidle whitelist +$pkg >/dev/null 2>&1 && ok=${'$'}((ok+1))
                cmd appops set $pkg RUN_IN_BACKGROUND allow >/dev/null 2>&1 && ok=${'$'}((ok+1))
                cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 && ok=${'$'}((ok+1))
                cmd appops set $pkg WAKE_LOCK allow >/dev/null 2>&1 && ok=${'$'}((ok+1))
                cmd appops set $pkg START_FOREGROUND allow >/dev/null 2>&1 && ok=${'$'}((ok+1))
                am set-standby-bucket $pkg active >/dev/null 2>&1 && ok=${'$'}((ok+1))
                echo -900 > /proc/$pid/oom_score_adj 2>/dev/null || true
                renice -n -10 -p $pid >/dev/null 2>&1 || true
                echo "OK:${'$'}ok/6"
            """.trimIndent()

            val execResult = runCatching {
                val proc = ProcessBuilder("su")
                    .redirectErrorStream(true)
                    .start()
                proc.outputStream.bufferedWriter().use { writer ->
                    writer.write(script)
                    writer.newLine()
                    writer.write("exit 0")
                    writer.newLine()
                    writer.flush()
                }
                val out = proc.inputStream.bufferedReader().use { it.readText() }.trim()
                val exit = proc.waitFor()
                exit to out
            }

            execResult.onSuccess { (exit, output) ->
                if (exit == 0) {
                    val summary = output.lineSequence().lastOrNull { it.startsWith("OK:") } ?: "OK"
                    _status.update {
                        it.copy(
                            rootState = RootState.GRANTED,
                            rootLastResult = summary,
                        )
                    }
                    if (startOomGuard && settings.isKeepAliveRootEnabled()) {
                        startRootOomGuard()
                    }
                } else {
                    stopRootOomGuard()
                    _status.update {
                        it.copy(
                            rootState = RootState.DENIED,
                            rootLastResult = "ERR:exit_$exit",
                        )
                    }
                }
            }.onFailure { e ->
                stopRootOomGuard()
                _status.update {
                    it.copy(
                        rootState = if (hasSuBinary()) RootState.DENIED else RootState.UNAVAILABLE,
                        rootLastResult = "ERR:${e.message ?: "su"}",
                    )
                }
            }
        }
    }

    private fun startRootOomGuard() {
        synchronized(rootLock) {
            val current = rootOomProcess
            if (current != null && isProcessAlive(current)) {
                _status.update { it.copy(rootOomGuardRunning = true) }
                return
            }
            val pid = Process.myPid()
            val guardScript = """
                while kill -0 $pid 2>/dev/null; do
                    echo -900 > /proc/$pid/oom_score_adj 2>/dev/null || true
                    sleep 30
                done
                exit 0
            """.trimIndent()
            runCatching {
                val proc = ProcessBuilder("su")
                    .redirectErrorStream(true)
                    .start()
                proc.outputStream.bufferedWriter().apply {
                    write(guardScript)
                    newLine()
                    flush()
                }
                rootOomProcess = proc
                _status.update { it.copy(rootOomGuardRunning = true) }
            }.onFailure {
                rootOomProcess = null
                _status.update { it.copy(rootOomGuardRunning = false) }
            }
        }
    }

    private fun stopRootOomGuard() {
        synchronized(rootLock) {
            rootOomProcess?.let { proc ->
                runCatching { proc.outputStream.close() }
                runCatching { proc.destroy() }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && proc.isAlive) {
                    runCatching { proc.destroyForcibly() }
                }
            }
            rootOomProcess = null
            _status.update { it.copy(rootOomGuardRunning = false) }
        }
    }

    private fun isProcessAlive(process: java.lang.Process): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            process.isAlive
        } else {
            runCatching {
                process.exitValue()
                false
            }.getOrDefault(true)
        }
    }

    private fun updateSilentAudio() {
        val shouldRun = settings.isKeepAliveSilentAudioEnabled()
        if (shouldRun) {
            startSilentAudio()
        } else {
            stopSilentAudio()
        }
    }

    private fun startSilentAudio() {
        synchronized(audioLock) {
            if (silentTrack != null || silentAudioJob?.isActive == true) {
                _status.update { it.copy(isSilentAudioRunning = true) }
                return
            }

            val sampleRate = KEEP_ALIVE_AUDIO_SAMPLE_RATE
            val baseSamples = generateSubAudibleKeepAlivePcm()
            val minBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(1024)
            val baseBytes = baseSamples.size * 2
            val staticSamples = if (baseBytes >= minBytes) {
                baseSamples
            } else {
                val repeats = ((minBytes + baseBytes - 1) / baseBytes).coerceAtLeast(1)
                ShortArray(baseSamples.size * repeats) { idx ->
                    baseSamples[idx % baseSamples.size]
                }
            }
            val sampleCount = staticSamples.size
            val bufferBytes = sampleCount * 2

            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val staticTrack = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull()

            if (staticTrack != null && staticTrack.state == AudioTrack.STATE_INITIALIZED) {
                staticTrack.setVolume(0f)
                val written = staticTrack.write(staticSamples, 0, staticSamples.size)
                val loopRes = staticTrack.setLoopPoints(0, sampleCount, -1)
                if (written > 0 && loopRes == AudioTrack.SUCCESS) {
                    runCatching { staticTrack.play() }
                    if (staticTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        silentTrack = staticTrack
                        _status.update { it.copy(isSilentAudioRunning = true) }
                        return
                    }
                }
                runCatching { staticTrack.release() }
            } else {
                staticTrack?.let { runCatching { it.release() } }
            }

            // Fallback to MODE_STREAM loop if MODE_STATIC looping is rejected by device HAL.
            val chunk = generateSubAudibleKeepAlivePcm(cycles = 1)
            val streamBufferBytes = maxOf(minBytes, chunk.size * 2)
            val streamTrack = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(streamBufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (streamTrack == null || streamTrack.state != AudioTrack.STATE_INITIALIZED) {
                streamTrack?.let { runCatching { it.release() } }
                Log.w(TAG, "Failed to start sub-audible keep-alive track")
                _status.update { it.copy(isSilentAudioRunning = false) }
                return
            }

            streamTrack.setVolume(0f)
            runCatching { streamTrack.play() }
            silentTrack = streamTrack
            _status.update { it.copy(isSilentAudioRunning = true) }
            silentAudioJob = scope.launch {
                try {
                    while (isActive && settings.isKeepAliveSilentAudioEnabled()) {
                        val written = streamTrack.write(chunk, 0, chunk.size)
                        if (written < 0) break
                    }
                } finally {
                    synchronized(audioLock) {
                        if (silentTrack === streamTrack) {
                            _status.update { it.copy(isSilentAudioRunning = false) }
                        }
                    }
                }
            }
        }
    }

    private fun stopSilentAudio() {
        synchronized(audioLock) {
            silentAudioJob?.cancel()
            silentAudioJob = null
            silentTrack?.let { track ->
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                    track.flush()
                    track.stop()
                }
                runCatching { track.release() }
            }
            silentTrack = null
            _status.update { it.copy(isSilentAudioRunning = false) }
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun updateWakeLocks() {
        val shouldHold = settings.isKeepAliveWakeLockEnabled()
        synchronized(wakeLockMutex) {
            if (shouldHold) {
                if (cpuWakeLock == null) {
                    val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    cpuWakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Muable:KeepAliveCpu")?.apply {
                        setReferenceCounted(false)
                        runCatching { acquire() }
                    }
                } else if (cpuWakeLock?.isHeld == false) {
                    runCatching { cpuWakeLock?.acquire() }
                }

                if (wifiLock == null) {
                    val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    @Suppress("DEPRECATION")
                    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                    } else {
                        WifiManager.WIFI_MODE_FULL_HIGH_PERF
                    }
                    wifiLock = wm?.createWifiLock(mode, "Muable:KeepAliveWifi")?.apply {
                        setReferenceCounted(false)
                        runCatching { acquire() }
                    }
                } else if (wifiLock?.isHeld == false) {
                    runCatching { wifiLock?.acquire() }
                }

                val held = cpuWakeLock?.isHeld == true || wifiLock?.isHeld == true
                _status.update { it.copy(isWakeLockHeld = held) }
            } else {
                cpuWakeLock?.let { wl ->
                    if (wl.isHeld) runCatching { wl.release() }
                }
                cpuWakeLock = null
                wifiLock?.let { wl ->
                    if (wl.isHeld) runCatching { wl.release() }
                }
                wifiLock = null
                _status.update { it.copy(isWakeLockHeld = false) }
            }
        }
    }

    companion object {
        private const val TAG = "KeepAliveManager"
        private const val SHIZUKU_PACKAGE_NAME = "moe.shizuku.privileged.api"
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 0x5A17
        private const val SHIZUKU_REAPPLY_INTERVAL_MS = 15 * 60 * 1000L
        internal const val KEEP_ALIVE_AUDIO_SAMPLE_RATE = 48_000
        internal const val KEEP_ALIVE_AUDIO_FREQ_HZ = 20
        internal const val KEEP_ALIVE_AUDIO_CYCLES = 10
        internal const val KEEP_ALIVE_AUDIO_AMPLITUDE = 6

        internal fun generateSubAudibleKeepAlivePcm(
            sampleRate: Int = KEEP_ALIVE_AUDIO_SAMPLE_RATE,
            frequencyHz: Int = KEEP_ALIVE_AUDIO_FREQ_HZ,
            cycles: Int = KEEP_ALIVE_AUDIO_CYCLES,
            amplitude: Int = KEEP_ALIVE_AUDIO_AMPLITUDE,
        ): ShortArray {
            val framesPerCycle = sampleRate / frequencyHz
            val totalFrames = framesPerCycle * cycles
            return ShortArray(totalFrames) { i ->
                val angle = 2.0 * Math.PI * frequencyHz * i / sampleRate
                kotlin.math.round(kotlin.math.sin(angle) * amplitude).toInt().toShort()
            }
        }
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
        private val SU_CANDIDATE_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/magisk/.core/bin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
        )

        @Volatile
        private var instance: KeepAliveManager? = null

        fun getInstance(context: Context): KeepAliveManager =
            instance ?: synchronized(this) {
                instance ?: KeepAliveManager(context).also { instance = it }
            }

        @SuppressLint("BatteryLife")
        fun createBatteryOptimizationIntent(context: Context): Intent =
            Intent(
                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}"),
            )

        fun createBatteryOptimizationFallbackIntent(): Intent =
            Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    }
}
