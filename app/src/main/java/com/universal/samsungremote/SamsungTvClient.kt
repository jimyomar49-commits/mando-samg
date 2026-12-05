package com.universal.samsungremote

import android.content.Context
import android.net.Uri
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Cliente para Samsung Smart TV (Tizen 2016+) por WebSocket.
 * Intenta wss://IP:8002 (con token) y, si falla, ws://IP:8001.
 */
class SamsungTvClient(
    context: Context,
    private val onStatus: (message: String, ok: Boolean) -> Unit
) {
    private val prefs = context.getSharedPreferences("samsung_remote", Context.MODE_PRIVATE)
    private val http: OkHttpClient = buildClient()

    @Volatile private var socket: WebSocket? = null
    @Volatile private var generation = 0
    @Volatile var isConnected = false
        private set

    fun connect(ip: String) {
        disconnect()
        val gen = ++generation
        open(ip, secure = true, gen = gen)
    }

    fun disconnect() {
        generation++
        isConnected = false
        socket?.close(1000, null)
        socket = null
    }

    private fun open(ip: String, secure: Boolean, gen: Int) {
        val name = Uri.encode(
            Base64.encodeToString("Mando Android".toByteArray(), Base64.NO_WRAP)
        )
        val token = prefs.getString("token_$ip", null)
        val base = if (secure) "wss://$ip:8002" else "ws://$ip:8001"
        var url = "$base/api/v2/channels/samsung.remote.control?name=$name"
        if (secure && !token.isNullOrEmpty()) url += "&token=$token"

        onStatus("Conectando a $ip… (acepta el aviso en la TV si aparece)", false)

        val request = Request.Builder().url(url).build()
        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (gen != generation) return
                handleMessage(ip, text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (gen != generation) return
                isConnected = false
                if (secure) {
                    open(ip, secure = false, gen = gen)
                } else {
                    onStatus("No se pudo conectar: ${t.message ?: "error"}", false)
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (gen != generation) return
                isConnected = false
                onStatus("Desconectado", false)
            }
        })
    }

    private fun handleMessage(ip: String, text: String) {
        try {
            val json = JSONObject(text)
            when (json.optString("event")) {
                "ms.channel.connect" -> {
                    val token = json.optJSONObject("data")?.optString("token").orEmpty()
                    if (token.isNotEmpty()) prefs.edit().putString("token_$ip", token).apply()
                    isConnected = true
                    onStatus("Conectado a $ip", true)
                }
                "ms.channel.unauthorized" ->
                    onStatus("La TV rechazó la conexión. Permite el dispositivo en la TV.", false)
                "ms.channel.timeOut" ->
                    onStatus("Tiempo agotado: acepta la conexión en la TV y reintenta.", false)
            }
        } catch (_: Exception) {
        }
    }

    fun sendKey(key: String): Boolean {
        val ws = socket ?: return false
        if (!isConnected) return false
        val msg = JSONObject()
            .put("method", "ms.remote.control")
            .put(
                "params", JSONObject()
                    .put("Cmd", "Click")
                    .put("DataOfCmd", key)
                    .put("Option", "false")
                    .put("TypeOfRemote", "SendRemoteKey")
            )
        return ws.send(msg.toString())
    }

    /** La TV usa certificado autofirmado: solo se usa para conexiones a la red local. */
    private fun buildClient(): OkHttpClient {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
        val ssl = SSLContext.getInstance("TLS")
        ssl.init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
        return OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, trustAll)
            .hostnameVerifier(HostnameVerifier { _, _ -> true })
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }
}
