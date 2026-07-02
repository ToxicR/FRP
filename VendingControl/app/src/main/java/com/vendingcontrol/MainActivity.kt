package com.vendingcontrol

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvDeviceId: TextView
    private lateinit var tvServerAddr: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvLogs: TextView

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != FrpcService.ACTION_STATUS_UPDATE) return
            val status = intent.getStringExtra(FrpcService.EXTRA_STATUS) ?: ""
            val log = intent.getStringExtra(FrpcService.EXTRA_LOG) ?: ""
            if (status.isNotEmpty()) tvStatus.text = "状态: $status"
            if (log.isNotEmpty()) appendLog(log)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvDeviceId = findViewById(R.id.tvDeviceId)
        tvServerAddr = findViewById(R.id.tvServerAddr)
        tvStatus = findViewById(R.id.tvStatus)
        tvLogs = findViewById(R.id.tvLogs)

        tvDeviceId.text = "设备编号: ${Constants.DEVICE_ID}"
        tvServerAddr.text = "服务器: ${Constants.SERVER_ADDR}:${Constants.SERVER_PORT}  远程端口: ${Constants.REMOTE_PORT}"

        startFrpcService()

        findViewById<Button>(R.id.btnReset).setOnClickListener {
            stopService(Intent(this, FrpcService::class.java))
            startFrpcService()
        }
    }

    override fun onResume() {
        super.onResume()
        // Sync current state from the service (handles app reopen after service was already running)
        tvStatus.text = "状态: ${FrpcService.currentStatus}"
        synchronized(FrpcService.recentLogs) {
            tvLogs.text = FrpcService.recentLogs.takeLast(10).joinToString("\n")
        }
        registerReceiver(statusReceiver, IntentFilter(FrpcService.ACTION_STATUS_UPDATE))
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(statusReceiver)
    }

    private fun startFrpcService() {
        val intent = Intent(this, FrpcService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun appendLog(line: String) {
        val current = tvLogs.text.toString()
        val lines = if (current.isEmpty()) listOf(line)
        else (current.lines() + line).takeLast(10)
        tvLogs.text = lines.joinToString("\n")
    }
}
