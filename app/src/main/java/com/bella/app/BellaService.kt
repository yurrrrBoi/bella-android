package com.bella.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.bella.app.commands.AndroidCommandActions
import com.bella.app.commands.CommandEngine
import com.bella.app.orb.OrbView
import com.bella.app.speech.SpeechInputManager
import com.bella.app.speech.WakeWord
import com.bella.app.tts.SystemTts
import com.bella.app.update.AppVersion
import com.bella.app.update.UpdateChecker
import com.bella.app.update.UpdateInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Runs Bella in the background: keeps listening for "Bella", answers by voice
 * and shows the floating orb on top of other apps.
 */
class BellaService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var tts: SystemTts
    private lateinit var commandEngine: CommandEngine
    private lateinit var speech: SpeechInputManager

    private val handler = Handler(Looper.getMainLooper())

    private var orbView: OrbView? = null
    private var handsFree = true
    private var listening = false
    private var awaitingCommand = false
    private var paused = false

    private val restart = Runnable { if (handsFree) startListening() }

    private val restartAfterSpeech = object : Runnable {
        override fun run() {
            if (!handsFree) return
            if (tts.speaking) handler.postDelayed(this, 250) else startListening()
        }
    }

    private val updateScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val updateCheck = object : Runnable {
        override fun run() {
            updateScope.launch {
                val info = UpdateChecker.check(AppVersion.name(this@BellaService))
                    ?: return@launch
                postUpdateNotification(info)
            }
            handler.postDelayed(this, UPDATE_CHECK_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        tts = SystemTts(this)
        commandEngine = CommandEngine(AndroidCommandActions(this))
        speech = SpeechInputManager(
            context = this,
            onResult = ::onHeard,
            onListeningChanged = { isListening ->
                listening = isListening
                orbView?.setListening(isListening)
            },
            onError = ::onSpeechError,
        )
        isRunning = true
        createChannel()
        startForegroundNotification()
        addOrb()
        startListening()
        handler.postDelayed(updateCheck, UPDATE_CHECK_DELAY_MS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> toggleHandsFree()
            ACTION_PAUSE -> pauseListening()
            ACTION_RESUME -> resumeListening()
            ACTION_EXIT -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        updateScope.cancel()
        speech.shutdown()
        tts.shutdown()
        removeOrb()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onHeard(text: String) {
        listening = false

        val command = when {
            handsFree && !awaitingCommand -> {
                if (!WakeWord.contains(text)) {
                    scheduleRestart()
                    return
                }
                val rest = WakeWord.command(text)
                if (rest.isEmpty()) {
                    awaitingCommand = true
                    tts.speak("Yes?")
                    scheduleAfterSpeech(300)
                    return
                }
                rest
            }

            else -> {
                awaitingCommand = false
                text
            }
        }

        if (command.isNotEmpty()) {
            val reply = commandEngine.handle(command) ?: NO_COMMAND_REPLY
            tts.speak(reply)
        }

        if (handsFree) scheduleAfterSpeech() else orbView?.setListening(false)
    }

    private fun onSpeechError(message: String) {
        listening = false
        awaitingCommand = false
        orbView?.setListening(false)

        if (message.contains("permission", ignoreCase = true)) {
            handsFree = false
            tts.speak(message)
            updateNotification()
            return
        }

        if (handsFree) scheduleRestart(1200) else tts.speak(message)
    }

    private fun startListening() {
        if (listening || paused) return
        speech.start()
    }

    private fun pauseListening() {
        paused = true
        handler.removeCallbacks(restart)
        handler.removeCallbacks(restartAfterSpeech)
        speech.cancel()
        orbView?.setListening(false)
    }

    private fun resumeListening() {
        if (!paused) return
        paused = false
        if (handsFree) startListening()
    }

    private fun scheduleRestart(delay: Long = 700) {
        handler.removeCallbacks(restart)
        if (handsFree) handler.postDelayed(restart, delay)
    }

    private fun scheduleAfterSpeech(delay: Long = 350) {
        handler.removeCallbacks(restart)
        handler.removeCallbacks(restartAfterSpeech)
        if (handsFree) handler.postDelayed(restartAfterSpeech, delay)
    }

    private fun toggleHandsFree() {
        handsFree = !handsFree
        if (handsFree) {
            startListening()
        } else {
            awaitingCommand = false
            handler.removeCallbacks(restart)
            handler.removeCallbacks(restartAfterSpeech)
            speech.stop()
        }
        updateNotification()
    }

    private fun openApp() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
        }
    }

    private fun addOrb() {
        if (orbView != null || !Settings.canDrawOverlays(this)) return

        val density = resources.displayMetrics.density
        val size = (ORB_SIZE_DP * density).toInt()
        val metrics = resources.displayMetrics

        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = metrics.widthPixels - size - (16 * density).toInt()
            y = (metrics.heightPixels * 0.35f).toInt()
        }

        val view = OrbView(
            context = this,
            onTap = ::toggleHandsFree,
            onLongPress = ::openApp,
            onMove = { dx, dy ->
                params.x = (params.x + dx).coerceIn(0, metrics.widthPixels - size)
                params.y = (params.y + dy).coerceIn(0, metrics.heightPixels - size)
                windowManager.updateViewLayout(orbView, params)
            },
        )

        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            return
        }

        orbView = view
        view.setListening(listening)
    }

    private fun removeOrb() {
        orbView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        orbView = null
    }

    private fun startForegroundNotification() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BellaService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val exitIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BellaService::class.java).setAction(ACTION_EXIT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Bella")
            .setContentText(
                if (handsFree) "Listening for \"Bella\"" else "Tap the orb to listen",
            )
            .setSmallIcon(R.drawable.ic_bella)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(
                0,
                if (handsFree) "Pause listening" else "Start listening",
                toggleIntent,
            )
            .addAction(0, "Exit", exitIntent)
            .build()
    }

    private fun updateNotification() {
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, buildNotification())
        } catch (_: Exception) {
        }
    }

    private fun postUpdateNotification(info: UpdateInfo) {
        try {
            val manager = getSystemService(NotificationManager::class.java)
            val open = PendingIntent.getActivity(
                this,
                3,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = NotificationCompat.Builder(this, UPDATE_CHANNEL_ID)
                .setContentTitle("Bella update available")
                .setContentText("Version ${info.version} is ready to download.")
                .setSmallIcon(R.drawable.ic_bella)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            manager.notify(UPDATE_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Bella",
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
            if (manager.getNotificationChannel(UPDATE_CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        UPDATE_CHANNEL_ID,
                        "Bella updates",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.bella.app.action.TOGGLE"
        const val ACTION_EXIT = "com.bella.app.action.EXIT"
        const val ACTION_PAUSE = "com.bella.app.action.PAUSE"
        const val ACTION_RESUME = "com.bella.app.action.RESUME"

        @Volatile
        var isRunning = false

        private const val CHANNEL_ID = "bella"
        private const val UPDATE_CHANNEL_ID = "bella-updates"
        private const val NOTIFICATION_ID = 1
        private const val UPDATE_NOTIFICATION_ID = 2
        private const val ORB_SIZE_DP = 92
        private const val UPDATE_CHECK_DELAY_MS = 20_000L
        private const val UPDATE_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L

        private const val NO_COMMAND_REPLY =
            "I'm not sure how to help with that. I can open apps, control music " +
                "and volume, and play songs."
    }
}
