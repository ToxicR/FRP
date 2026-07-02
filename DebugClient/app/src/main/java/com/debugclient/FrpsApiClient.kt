package com.debugclient

import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ProxyInfo(
    val name: String,
    val status: String,
    val curConns: Int,
    val remotePort: Int,
    val lastStartTime: String,
)

object FrpsApiClient {

    /**
     * Fetches TCP proxy list from frps dashboard API.
     * Runs on background thread; throws on failure.
     */
    fun getProxies(
        serverAddr: String,
        dashboardPort: Int,
        user: String,
        password: String,
    ): List<ProxyInfo> {
        val url = URL("http://$serverAddr:$dashboardPort/api/proxy/tcp")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            if (user.isNotEmpty()) {
                val cred = Base64.encodeToString("$user:$password".toByteArray(), Base64.NO_WRAP)
                conn.setRequestProperty("Authorization", "Basic $cred")
            }
            val code = conn.responseCode
            if (code != 200) throw Exception("HTTP $code")
            val json = conn.inputStream.bufferedReader().readText()
            return parseProxies(json)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseProxies(json: String): List<ProxyInfo> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("proxies") ?: return emptyList()
        val result = mutableListOf<ProxyInfo>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val conf = obj.optJSONObject("conf")
            result += ProxyInfo(
                name = obj.optString("name", ""),
                status = obj.optString("status", "unknown"),
                curConns = obj.optInt("curConns", 0),
                remotePort = conf?.optInt("remotePort", 0) ?: 0,
                lastStartTime = obj.optString("lastStartTime", "—"),
            )
        }
        return result
    }
}
