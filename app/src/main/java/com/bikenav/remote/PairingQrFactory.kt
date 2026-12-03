package com.bikenav.remote

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.Inet4Address
import java.net.NetworkInterface

object PairingQrFactory {
    fun localIpv4Addresses(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .sortedByDescending { it.name.contains("wlan", ignoreCase = true) || it.name.contains("ap", ignoreCase = true) }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .map { it.hostAddress }
            .filter(::isPrivateIpv4)
            .distinct()
    }.getOrElse { emptyList() }

    private fun isPrivateIpv4(address: String?): Boolean {
        if (address.isNullOrBlank()) return false
        val octets = address.split('.')
        if (octets.size != 4 || octets.any { it.toIntOrNull()?.let { value -> value !in 0..255 } != false }) {
            return false
        }
        val first = octets[0].toInt()
        val second = octets[1].toInt()
        if (first == 127) return false
        return first == 10 ||
            (first == 172 && second in 16..31) ||
            (first == 192 && second == 168)
    }

    fun pairingUrl(token: String, address: String? = localIpv4Addresses().firstOrNull()): String? =
        address?.let { "http://$it:$REMOTE_PORT/#pair=$token" }

    fun qrCode(content: String, size: Int = 512): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        return Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565).also { bitmap ->
            for (x in 0 until size) {
                for (y in 0 until size) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) Color.rgb(17, 24, 21) else Color.rgb(244, 247, 245))
                }
            }
        }
    }
}
