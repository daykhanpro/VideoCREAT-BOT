package com.akdepe.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager

// Wideo taýýarlanýarka programma fonda ýapylmaz ýaly
class Work : Service() {
    private var lock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("work", "Wideo taýýarlamak", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "work")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Akdepe Ai")
            .setContentText("Wideo taýýarlanýar…")
            .setOngoing(true)
            .build()
        startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (lock == null) lock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "akdepe:work")
            .apply { acquire(10 * 60_000L) }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        lock?.let { if (it.isHeld) it.release() }
        lock = null
    }

    companion object {
        private const val STOP = "stop"
        fun start(context: Context) {
            runCatching { context.startForegroundService(Intent(context, Work::class.java)) }
        }
        fun stop(context: Context) {
            runCatching { context.startService(Intent(context, Work::class.java).setAction(STOP)) }
        }
    }
}
