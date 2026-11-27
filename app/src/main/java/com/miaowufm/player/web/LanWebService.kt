package com.miaowufm.player.web

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.miaowufm.player.MiaoWuFMApp
import com.miaowufm.player.R
import com.miaowufm.player.data.repo.MiaoWuRepository

class LanWebService : Service() {
    companion object {
        const val DEFAULT_PORT = 8765
        private const val CHANNEL_ID = "miaowu_lan_web"
        private const val NOTIFICATION_ID = 8765
        const val ACTION_START = "com.miaowufm.player.web.START"
        const val ACTION_STOP = "com.miaowufm.player.web.STOP"
        private const val EXTRA_PORT = "port"

        fun start(context: Context, port: Int = LanWebStatusStore.readPort(context)) {
            val intent = Intent(context, LanWebService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, port.coerceIn(1024, 65535))
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, LanWebService::class.java).setAction(ACTION_STOP))
        }
    }

    private var server: LanWebServer? = null
    private var sessions: LanWebSessionStore? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopServer()
            stopSelf()
            return START_NOT_STICKY
        }
        val port = (intent?.getIntExtra(EXTRA_PORT, LanWebStatusStore.readPort(this)) ?: LanWebStatusStore.readPort(this))
            .coerceIn(1024, 65535)
        startServer(port)
        return START_NOT_STICKY
    }

    private fun startServer(port: Int) {
        if (server != null) return
        LanWebStatusStore.starting(port)
        val app = application as MiaoWuFMApp
        val sessionStore = LanWebSessionStore()
        val webServer = LanWebServer(LanWebFacade(MiaoWuRepository(), app.playerManager), sessionStore, port)
        webServer.attachAssets(this)
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(port), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification(port))
            }
            webServer.start(NanoHttpdSocketReadiness.SOCKET_READ_TIMEOUT, false)
            sessions = sessionStore
            server = webServer
            LanWebStatusStore.running(port, sessionStore.pairingToken(), this)
            updateNotification(port)
        } catch (error: Throwable) {
            runCatching { webServer.stop() }
            LanWebStatusStore.stopped(error.message ?: "局域网服务启动失败", port)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopServer() {
        runCatching { server?.stop() }
        sessions?.clear()
        server = null
        sessions = null
        LanWebStatusStore.stopped()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "局域网 Web 服务", NotificationManager.IMPORTANCE_LOW).apply {
                description = "用户主动开启的喵呜FM局域网控制服务"
                setShowBadge(false)
            }
        )
    }

    private fun notification(port: Int): Notification {
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, LanWebService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("喵呜FM局域网 Web 服务")
            .setContentText("端口 $port · 仅在 App 内主动开启")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "停止服务", stopIntent).build())
            .build()
    }

    private fun updateNotification(port: Int) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(port))
    }
}

private object NanoHttpdSocketReadiness {
    const val SOCKET_READ_TIMEOUT = 5_000
}
