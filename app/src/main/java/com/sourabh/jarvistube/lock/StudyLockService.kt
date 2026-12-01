package com.sourabh.jarvistube.lock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.sourabh.jarvistube.Graph
import com.sourabh.jarvistube.MainActivity

private const val CHANNEL = "study_lock"
private const val NOTIFICATION = 2001

/** Keeps a session alive when you leave the app, shows the time left, and ends it on time. */
class StudyLockService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var seconds = 0
    private var guard: LockGuard? = null
    /** The guard looks at the app in front four times a second, so a blocked app barely shows. */
    private val watch = object : Runnable {
        override fun run() {
            if (!Graph.study.lockActive) return
            guard?.check()
            handler.postDelayed(this, 250)
        }
    }
    private val tick = object : Runnable {
        override fun run() {
            Graph.study.tick()
            if (!Graph.study.lockActive) {
                guard?.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            // Keeps "X min left" current, and brings the notification back if it was swiped away.
            if (++seconds % 15 == 0) {
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification())
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        running = true
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Lock Study Session", NotificationManager.IMPORTANCE_LOW)
        )
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION, notification())
        }
        handler.removeCallbacks(tick)
        tick.run()
        if (guard == null) guard = LockGuard(this)
        handler.removeCallbacks(watch)
        watch.run()
        return START_STICKY
    }

    /** PlayBook swiped away from Recents during a lock: open it straight back on the video. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (Graph.study.lockActive) runCatching { startActivity(studyIntent(this)) }
        super.onTaskRemoved(rootIntent)
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Study session locked, ${minutesLeftText(Graph.study.lockRemainingMs)}")
            .setContentText("Only PlayBook and Phone work until the timer ends")
            .setWhen(System.currentTimeMillis() + Graph.study.lockRemainingMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        handler.removeCallbacks(watch)
        guard?.stop()
        super.onDestroy()
    }

    companion object {
        /** Whether the service is alive; the guard restarts it if the system stopped it. */
        var running = false
            private set

        fun start(context: Context) {
            // Allowed from the background too: "Display over other apps" exempts PlayBook.
            runCatching { context.startForegroundService(Intent(context, StudyLockService::class.java)) }
        }
    }
}

/** A session still running after a restart carries on. */
class LockBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Graph.study.lockActive) {
            // The phone was switched off during a lock: the lock carries on with the time that was
            // left (time switched off never counts), and the locked video opens straight away.
            StudyLockService.start(context)
            runCatching { context.startActivity(studyIntent(context)) }
        }
    }
}

/** For development only. Protected by DUMP, so only adb on a computer can send it: nothing on the phone can. */
class LockEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Test only, from adb: --ei visualLockMinutes 2 starts a short Visual Study lock instead
        // (and ends nothing).
        val testMinutes = intent.getIntExtra("visualLockMinutes", 0)
        if (testMinutes > 0) { com.sourabh.jarvistube.data.VisualMode.lockMinutes(testMinutes); return }
        Graph.study.endLockEarly()
        com.sourabh.jarvistube.data.VisualMode.endLockEarly()
        if (intent.getBooleanExtra("resetExits", false)) Graph.study.resetExitUses()
    }
}
