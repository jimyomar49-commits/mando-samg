package com.universal.samsungremote

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** Busca Samsung TVs en la red local con SSDP. */
object TvDiscovery {
    private val locationRegex = Regex("(?i)location:\\s*https?://([^:/\\s]+)")

    fun scan(context: Context, onResult: (List<String>) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            val found = linkedSetOf<String>()
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val lock = wifi.createMulticastLock("samsung_remote_ssdp").apply {
                setReferenceCounted(false); acquire()
            }
            try {
                val request = ("M-SEARCH * HTTP/1.1\r\n" +
                        "HOST: 239.255.255.250:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\n" +
                        "MX: 2\r\n" +
                        "ST: urn:samsung.com:device:RemoteControlReceiver:1\r\n\r\n").toByteArray()
                DatagramSocket().use { socket ->
                    socket.soTimeout = 1000
                    val group = InetAddress.getByName("239.255.255.250")
                    repeat(2) { socket.send(DatagramPacket(request, request.size, group, 1900)) }
                    val end = System.currentTimeMillis() + 4000
                    val buf = ByteArray(2048)
                    while (System.currentTimeMillis() < end) {
                        try {
                            val p = DatagramPacket(buf, buf.size)
                            socket.receive(p)
                            val text = String(p.data, 0, p.length)
                            locationRegex.find(text)?.groupValues?.get(1)?.let { found += it }
                        } catch (_: Exception) {
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                lock.release()
            }
            main.post { onResult(found.toList()) }
        }.start()
    }
}
