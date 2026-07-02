package com.debugclient

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    companion object {
        const val PREF_NAME = "debug_prefs"
        const val PREF_SERVER_ADDR = "server_addr"
        const val PREF_FRP_PORT = "frp_port"
        const val PREF_DASH_PORT = "dashboard_port"
        const val PREF_DASH_USER = "dashboard_user"
        const val PREF_DASH_PASS = "dashboard_pass"

        const val DEFAULT_SERVER_ADDR = "111.228.42.224"
        const val DEFAULT_FRP_PORT = "7000"
        const val DEFAULT_DASH_PORT = "7500"
        const val REMOTE_ADB_PORT = 18001
    }

    private lateinit var etServerAddr: EditText
    private lateinit var etFrpPort: EditText
    private lateinit var etDashPort: EditText
    private lateinit var etDashUser: EditText
    private lateinit var etDashPass: EditText
    private lateinit var tvDashUrl: TextView
    private lateinit var tvAdbCmd: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        title = "DebugClient"

        etServerAddr = findViewById(R.id.etServerAddr)
        etFrpPort = findViewById(R.id.etFrpPort)
        etDashPort = findViewById(R.id.etDashPort)
        etDashUser = findViewById(R.id.etDashUser)
        etDashPass = findViewById(R.id.etDashPass)
        tvDashUrl = findViewById(R.id.tvDashUrl)
        tvAdbCmd = findViewById(R.id.tvAdbCmd)

        loadPrefs()
        refreshDisplay()

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            savePrefs()
            refreshDisplay()
            Toast.makeText(this, "配置已保存", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnCopyDash).setOnClickListener {
            copyText(tvDashUrl.text.toString())
        }

        findViewById<Button>(R.id.btnCopyAdb).setOnClickListener {
            copyText(tvAdbCmd.text.toString())
        }

        findViewById<Button>(R.id.btnDeviceStatus).setOnClickListener {
            startActivity(Intent(this, DeviceStatusActivity::class.java))
        }
    }

    private fun loadPrefs() {
        val p = prefs()
        etServerAddr.setText(p.getString(PREF_SERVER_ADDR, DEFAULT_SERVER_ADDR))
        etFrpPort.setText(p.getString(PREF_FRP_PORT, DEFAULT_FRP_PORT))
        etDashPort.setText(p.getString(PREF_DASH_PORT, DEFAULT_DASH_PORT))
        etDashUser.setText(p.getString(PREF_DASH_USER, "admin"))
        etDashPass.setText(p.getString(PREF_DASH_PASS, "SWGVPbEai7KvjzTX"))
    }

    private fun savePrefs() {
        prefs().edit()
            .putString(PREF_SERVER_ADDR, etServerAddr.text.toString().trim())
            .putString(PREF_FRP_PORT, etFrpPort.text.toString().trim())
            .putString(PREF_DASH_PORT, etDashPort.text.toString().trim())
            .putString(PREF_DASH_USER, etDashUser.text.toString().trim())
            .putString(PREF_DASH_PASS, etDashPass.text.toString())
            .apply()
    }

    private fun refreshDisplay() {
        val addr = etServerAddr.text.toString().trim()
        val dashPort = etDashPort.text.toString().trim()
        tvDashUrl.text = "http://$addr:$dashPort"
        tvAdbCmd.text = "adb connect $addr:$REMOTE_ADB_PORT"
    }

    private fun copyText(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("text", text))
        Toast.makeText(this, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    private fun prefs() = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
}
