package com.debugclient

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class DeviceStatusActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar
    private lateinit var llDevices: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var btnRefresh: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_device_status)
        title = "设备状态"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        progressBar = findViewById(R.id.progressBar)
        llDevices = findViewById(R.id.llDevices)
        tvEmpty = findViewById(R.id.tvEmpty)
        btnRefresh = findViewById(R.id.btnRefresh)

        btnRefresh.setOnClickListener { loadDevices() }
        loadDevices()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun loadDevices() {
        val p = getSharedPreferences(MainActivity.PREF_NAME, MODE_PRIVATE)
        val addr = p.getString(MainActivity.PREF_SERVER_ADDR, "") ?: ""
        val dashPort = p.getString(MainActivity.PREF_DASH_PORT, "7500")?.toIntOrNull() ?: 7500
        val user = p.getString(MainActivity.PREF_DASH_USER, "admin") ?: "admin"
        val pass = p.getString(MainActivity.PREF_DASH_PASS, "") ?: ""

        if (addr.isEmpty()) {
            tvEmpty.text = "请先在主界面配置服务器地址"
            tvEmpty.visibility = View.VISIBLE
            return
        }

        progressBar.visibility = View.VISIBLE
        llDevices.visibility = View.GONE
        tvEmpty.visibility = View.GONE
        btnRefresh.isEnabled = false

        Thread {
            try {
                val proxies = FrpsApiClient.getProxies(addr, dashPort, user, pass)
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnRefresh.isEnabled = true
                    showDevices(proxies)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progressBar.visibility = View.GONE
                    btnRefresh.isEnabled = true
                    val msg = "获取失败: ${e.message}"
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    tvEmpty.text = msg
                    tvEmpty.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun showDevices(proxies: List<ProxyInfo>) {
        llDevices.removeAllViews()
        if (proxies.isEmpty()) {
            tvEmpty.text = "当前没有在线设备"
            tvEmpty.visibility = View.VISIBLE
            return
        }
        tvEmpty.visibility = View.GONE
        llDevices.visibility = View.VISIBLE
        proxies.forEach { proxy ->
            val item = layoutInflater.inflate(R.layout.item_device, llDevices, false)
            item.findViewById<TextView>(R.id.tvName).text = proxy.name
            val tvStatus = item.findViewById<TextView>(R.id.tvStatus)
            tvStatus.text = if (proxy.status == "online") "在线" else "离线"
            tvStatus.setTextColor(if (proxy.status == "online") Color.parseColor("#2E7D32") else Color.parseColor("#C62828"))
            item.findViewById<TextView>(R.id.tvConns).text = "活跃连接: ${proxy.curConns}"
            item.findViewById<TextView>(R.id.tvRemotePort).text =
                if (proxy.remotePort > 0) "远程端口: ${proxy.remotePort}" else ""
            item.findViewById<TextView>(R.id.tvLastStart).text = "最近启动: ${proxy.lastStartTime}"
            llDevices.addView(item)
        }
    }
}
