package com.example.services

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.R
import com.example.data.local.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class FocentraSfx {
    BUTTON_TAP,
    FOCUS_START,
    FOCUS_COMPLETE,
    BREAK_START,
    BREAK_COMPLETE,
    DAILY_GOAL,
    STREAK_MILESTONE,
    ACHIEVEMENT_UNLOCK,
    BADGE_COLLECT,
    TIMER_WARNING
}

enum class FocentraAlarmSound(val key: String, val label: String, val description: String, val rawResId: Int) {
    SOFT_BELL("SOFT_BELL", "Soft Bell", "Calm singing bowl chime", R.raw.alarm_soft_bell),
    CLASSIC_CHIME("CLASSIC_CHIME", "Classic Chime", "Warm gentle melody", R.raw.alarm_classic_chime),
    GENTLE_DIGITAL("GENTLE_DIGITAL", "Gentle Digital", "Clean modern triple pulse", R.raw.alarm_gentle_digital),
    DEEP_FOCUS_BELL("DEEP_FOCUS_BELL", "Deep Focus Bell", "Low resonant bronze tone", R.raw.alarm_deep_focus_bell);

    companion object {
        fun fromKey(key: String): FocentraAlarmSound =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SOFT_BELL
    }
}

enum class FocentraHaptic {
    TAP,
    START,
    COMPLETE,
    MILESTONE
}

/**
 * Offline, zero-cost sound effect, alarm, and haptic manager for Focentra.
 * - Uses SoundPool for crisp zero-latency UI/feedback sounds.
 * - Uses MediaPlayer for focus completion alarms with a strict auto-stop timeout.
 * - Respects Android volume, Silent/Vibrate mode, Do Not Disturb, and user toggles.
 * - Prevents overlapping alarms and releases all resources cleanly.
 */
class FocentraSoundManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val soundIds = mutableMapOf<FocentraSfx, Int>()
    private val loadedSoundIds = mutableSetOf<Int>()
    private var soundPool: SoundPool? = null
    private var alarmPlayer: MediaPlayer? = null
    private var alarmAutoStopJob: Job? = null
    private var lastPlayedSfxAt = 0L
    private var lastAlarmKey: String = ""

    @Volatile
    private var latestPrefs: UserPreferences = UserPreferences()

    init {
        initSoundPool()
    }

    fun updatePreferences(prefs: UserPreferences) {
        latestPrefs = prefs
    }

    private fun initSoundPool() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pool = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attrs)
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedSoundIds) { loadedSoundIds.add(sampleId) }
            }
        }
        soundPool = pool
        runCatching {
            soundIds[FocentraSfx.BUTTON_TAP] = pool.load(appContext, R.raw.sfx_button_tap, 1)
            soundIds[FocentraSfx.FOCUS_START] = pool.load(appContext, R.raw.sfx_focus_start, 1)
            soundIds[FocentraSfx.FOCUS_COMPLETE] = pool.load(appContext, R.raw.sfx_focus_complete, 1)
            soundIds[FocentraSfx.BREAK_START] = pool.load(appContext, R.raw.sfx_break_start, 1)
            soundIds[FocentraSfx.BREAK_COMPLETE] = pool.load(appContext, R.raw.sfx_break_complete, 1)
            soundIds[FocentraSfx.DAILY_GOAL] = pool.load(appContext, R.raw.sfx_daily_goal, 1)
            soundIds[FocentraSfx.STREAK_MILESTONE] = pool.load(appContext, R.raw.sfx_streak_milestone, 1)
            soundIds[FocentraSfx.ACHIEVEMENT_UNLOCK] = pool.load(appContext, R.raw.sfx_achievement_unlock, 1)
            soundIds[FocentraSfx.BADGE_COLLECT] = pool.load(appContext, R.raw.sfx_badge_collect, 1)
            soundIds[FocentraSfx.TIMER_WARNING] = pool.load(appContext, R.raw.sfx_timer_warning, 1)
        }
    }

    private fun isDeviceSilentOrDnd(): Boolean {
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return true
        val filter = notificationManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        return filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
            filter == NotificationManager.INTERRUPTION_FILTER_ALARMS && false
    }

    private fun isDndBlockingNotifications(): Boolean {
        val filter = notificationManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        return filter != NotificationManager.INTERRUPTION_FILTER_ALL
    }

    private fun isSfxAllowed(sfx: FocentraSfx, prefs: UserPreferences, ignoreToggle: Boolean): Boolean {
        if (isDeviceSilentOrDnd() || isDndBlockingNotifications()) return false
        if (ignoreToggle) return true
        if (!prefs.masterSoundEnabled) return false
        return when (sfx) {
            FocentraSfx.BUTTON_TAP -> prefs.uiSoundsEnabled
            FocentraSfx.FOCUS_START,
            FocentraSfx.FOCUS_COMPLETE,
            FocentraSfx.BREAK_START,
            FocentraSfx.BREAK_COMPLETE,
            FocentraSfx.TIMER_WARNING -> prefs.uiSoundsEnabled || prefs.timerAlarmSoundEnabled
            FocentraSfx.DAILY_GOAL,
            FocentraSfx.ACHIEVEMENT_UNLOCK,
            FocentraSfx.BADGE_COLLECT -> prefs.achievementSoundsEnabled
            FocentraSfx.STREAK_MILESTONE -> prefs.streakSoundsEnabled
        }
    }

    fun playSfx(
        sfx: FocentraSfx,
        prefs: UserPreferences = latestPrefs,
        volume: Float = 0.72f,
        ignoreToggle: Boolean = false
    ) {
        if (!isSfxAllowed(sfx, prefs, ignoreToggle)) return
        val now = System.currentTimeMillis()
        if (sfx == FocentraSfx.BUTTON_TAP && now - lastPlayedSfxAt < 65L) return
        lastPlayedSfxAt = now

        val sampleId = soundIds[sfx] ?: return
        val isLoaded = synchronized(loadedSoundIds) { loadedSoundIds.contains(sampleId) }
        if (!isLoaded) return
        val v = volume.coerceIn(0.05f, 1.0f)
        runCatching {
            soundPool?.play(sampleId, v, v, 1, 0, 1.0f)
        }
    }

    fun previewSfx(sfx: FocentraSfx) {
        playSfx(sfx, ignoreToggle = true, volume = 0.8f)
    }

    /**
     * Triggers the focus-completion alarm once per unique sessionKey.
     * Respects Silent/DND and user toggles, stops any previous alarm, and auto-stops after 6 seconds.
     */
    fun playFocusCompleteAlarm(
        prefs: UserPreferences = latestPrefs,
        sessionKey: String = ""
    ) {
        if (sessionKey.isNotBlank() && sessionKey == lastAlarmKey) return
        if (sessionKey.isNotBlank()) lastAlarmKey = sessionKey

        if (prefs.alarmVibrationEnabled && prefs.hapticsEnabled) {
            performHaptic(FocentraHaptic.COMPLETE, prefs)
        }
        if (!prefs.masterSoundEnabled || !prefs.timerAlarmSoundEnabled) return
        if (isDeviceSilentOrDnd()) return
        val sound = FocentraAlarmSound.fromKey(prefs.selectedAlarmSound)
        playAlarmInternal(sound, isPreview = false)
    }

    fun previewAlarm(sound: FocentraAlarmSound) {
        if (isDeviceSilentOrDnd()) {
            // Fall back to a gentle haptic so users understand silent mode is active
            performHaptic(FocentraHaptic.TAP, ignoreToggle = true)
            return
        }
        playAlarmInternal(sound, isPreview = true)
    }

    private fun playAlarmInternal(sound: FocentraAlarmSound, isPreview: Boolean) {
        stopAlarm()
        val usage = if (isPreview) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_NOTIFICATION_EVENT
        val player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                val afd = appContext.resources.openRawResourceFd(sound.rawResId)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = false
                setVolume(0.85f, 0.85f)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (alarmPlayer === mp) alarmPlayer = null
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (alarmPlayer === mp) alarmPlayer = null
                    true
                }
                prepare()
                start()
            }
        }.getOrNull() ?: return

        alarmPlayer = player
        alarmAutoStopJob = scope.launch {
            delay(6000L)
            if (alarmPlayer === player) {
                stopAlarm()
            }
        }
    }

    fun stopAlarm() {
        alarmAutoStopJob?.cancel()
        alarmAutoStopJob = null
        val player = alarmPlayer
        alarmPlayer = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
    }

    fun resetAlarmSessionGuard() {
        lastAlarmKey = ""
    }

    fun performHaptic(
        type: FocentraHaptic,
        prefs: UserPreferences = latestPrefs,
        ignoreToggle: Boolean = false
    ) {
        if (!ignoreToggle && !prefs.hapticsEnabled) return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (type) {
                    FocentraHaptic.TAP -> VibrationEffect.createOneShot(18L, 80)
                    FocentraHaptic.START -> VibrationEffect.createOneShot(32L, 120)
                    FocentraHaptic.COMPLETE -> VibrationEffect.createWaveform(longArrayOf(0, 70, 90, 110), intArrayOf(0, 160, 0, 200), -1)
                    FocentraHaptic.MILESTONE -> VibrationEffect.createWaveform(longArrayOf(0, 45, 55, 55, 55, 85), intArrayOf(0, 130, 0, 170, 0, 210), -1)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val ms = when (type) {
                    FocentraHaptic.TAP -> 18L
                    FocentraHaptic.START -> 32L
                    FocentraHaptic.COMPLETE -> 180L
                    FocentraHaptic.MILESTONE -> 140L
                }
                vibrator.vibrate(ms)
            }
        }
    }

    fun release() {
        stopAlarm()
        runCatching { soundPool?.release() }
        soundPool = null
        soundIds.clear()
        synchronized(loadedSoundIds) { loadedSoundIds.clear() }
    }
}
