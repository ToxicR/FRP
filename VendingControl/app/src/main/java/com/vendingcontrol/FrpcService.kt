package com.vendingcontrol

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class FrpcService : Service() {

    companion object {
        const val TAG = "FrpcService"
        const val ACTION_STATUS_UPDATE = "com.vendingcontrol.STATUS_UPDATE"
        const val EXTRA_STATUS = "extra_status"
        const val EXTRA_LOG = "extra_log"

        @Volatile var currentStatus = "未启动"
        val recentLogs = ArrayList<String>(50)
    }

    private val running = AtomicBoolean(false)
    private var frpcThread: Thread? = null
    private var process: Process? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(Constants.NOTIFICATION_ID, buildNotification("frpc 启动中"))
        if (running.compareAndSet(false, true)) {
            frpcThread = Thread(::runFrpc, "frpc-thread").also { it.start() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running.set(false)
        process?.destroyForcibly()
        frpcThread?.interrupt()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun runFrpc() {
        while (running.get()) {
            try {
                val binary = extractBinary()
                val config = writeConfig()
                pushStatus("连接中", "正在连接到 ${Constants.SERVER_ADDR}...")

                val proc = ProcessBuilder(binary.absolutePath, "-c", config.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                process = proc

                proc.inputStream.bufferedReader().forEachLine { line ->
                    Log.d(TAG, line)
                    when {
                        line.contains("login to server success") ||
                        line.contains("start proxy success") -> pushStatus("已连接", line)
                        line.contains("login to server failed") ||
                        line.contains("connection is closed") ||
                        line.contains("connection refused") -> pushStatus("已断开", line)
                        else -> pushLog(line)
                    }
                }

                proc.waitFor()
                pushStatus("已断开", "frpc 进程退出，5秒后重连...")
            } catch (e: Exception) {
                if (e is InterruptedException) return
                Log.e(TAG, "frpc error", e)
                pushStatus("错误", "异常: ${e.message}")
            }

            try {
                Thread.sleep(5000)
            } catch (e: InterruptedException) {
                return
            }
        }
    }

    private fun extractBinary(): File {
        val file = File(filesDir, "frpc")
        if (!file.exists()) {
            assets.open("frpc").use { src ->
                FileOutputStream(file).use { dst -> src.copyTo(dst) }
            }
        }
        file.setExecutable(true)
        try {
            Runtime.getRuntime().exec(arrayOf("chmod", "755", file.absolutePath)).waitFor()
        } catch (_: Exception) {}
        return file
    }

    private fun writeConfig(): File {
        val content = if (Constants.USE_TOML_CONFIG) buildToml(Constants.DEVICE_ID) else buildIni(Constants.DEVICE_ID)
        val ext = if (Constants.USE_TOML_CONFIG) "toml" else "ini"
        return File(filesDir, "frpc.$ext").also { it.writeText(content) }
    }

    private fun buildIni(deviceId: String) = buildString {
        appendLine("[common]")
        appendLine("server_addr = ${Constants.SERVER_ADDR}")
        appendLine("server_port = ${Constants.SERVER_PORT}")
        appendLine("token = ${Constants.FRP_TOKEN}")
        appendLine()
        appendLine("[adb_$deviceId]")
        appendLine("type = tcp")
        appendLine("local_ip = 127.0.0.1")
        appendLine("local_port = ${Constants.LOCAL_PORT}")
        appendLine("remote_port = ${Constants.REMOTE_PORT}")
    }

    private fun buildToml(deviceId: String) = buildString {
        appendLine("serverAddr = \"${Constants.SERVER_ADDR}\"")
        appendLine("serverPort = ${Constants.SERVER_PORT}")
        appendLine()
        appendLine("[auth]")
        appendLine("method = \"token\"")
        appendLine("token = \"${Constants.FRP_TOKEN}\"")
        appendLine()
        appendLine("[[proxies]]")
        appendLine("name = \"adb_$deviceId\"")
        appendLine("type = \"tcp\"")
        appendLine("localIP = \"127.0.0.1\"")
        appendLine("localPort = ${Constants.LOCAL_PORT}")
        appendLine("remotePort = ${Constants.REMOTE_PORT}")
    }

    private fun pushLog(line: String) {
        synchronized(recentLogs) {
            if (recentLogs.size >= 50) recentLogs.removeAt(0)
            recentLogs.add(line)
        }
        sendBroadcast(Intent(ACTION_STATUS_UPDATE).apply {
            putExtra(EXTRA_STATUS, currentStatus)
            putExtra(EXTRA_LOG, line)
        })
    }

    private fun pushStatus(status: String, log: String) {
        currentStatus = status
        updateNotification(status)
        pushLog(log)
        // Also send a dedicated status broadcast so UI updates text immediately
        sendBroadcast(Intent(ACTION_STATUS_UPDATE).apply {
            putExtra(EXTRA_STATUS, status)
            putExtra(EXTRA_LOG, log)
        })
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                Constants.NOTIFICATION_CHANNEL_ID,
                "frpc 内网穿透",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "保持 frpc 后台运行" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String) =
        NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID)
            .setContentTitle("VendingControl")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0,
                    Intent(this, MainActivity::class.java),
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                        PendingIntent.FLAG_IMMUTABLE else 0
                )
            )
            .build()

    private fun updateNotification(status: String) {
        getSystemService(NotificationManager::class.java)
            .notify(Constants.NOTIFICATION_ID, buildNotification("frpc: $status"))
    }
}
