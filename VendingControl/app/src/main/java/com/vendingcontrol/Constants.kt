package com.vendingcontrol

object Constants {
    // ---- 服务器信息（与 server/frps.toml 一致）----
    const val SERVER_ADDR = "111.228.42.224"
    const val SERVER_PORT = 7000
    const val FRP_TOKEN = "caMBHGdti8hA5VTrDNIYfPJSsOuk4XxK"
    // --------------------------------

    const val DEVICE_ID = "001"

    const val REMOTE_PORT = 18001
    const val LOCAL_PORT = 5555

    // frp >= 0.52 使用 TOML 格式
    const val USE_TOML_CONFIG = true

    const val NOTIFICATION_CHANNEL_ID = "frpc_channel"

    const val NOTIFICATION_ID = 1001
}
