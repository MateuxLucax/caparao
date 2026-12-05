package dev.mateux.caparao.data.network

import java.net.InetAddress
import java.net.URI

object ServerUrl {

    fun isValid(url: String): Boolean {
        val uri = parse(url) ?: return false
        return uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrEmpty()
    }

    fun isCleartext(url: String): Boolean {
        if (parse(url)?.scheme?.lowercase() != "http") return false
        return !host(url).isNullOrEmpty()
    }

    private fun parse(url: String): URI? = try {
        URI(url.trim())
    } catch (e: Exception) {
        null
    }

    fun host(url: String): String? = parse(url)?.host?.lowercase()?.removeSurrounding("[", "]")?.ifEmpty { null }

    fun isLocalAddress(address: InetAddress): Boolean {
        val bytes = address.address.map { it.toInt() and 0xFF }
        return if (bytes.size == 4) {
            val (a, b) = bytes
            a == 10 || a == 127 || (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
                (a == 169 && b == 254) || (a == 100 && b in 64..127)
        } else {
            val loopback = bytes.dropLast(1).all { it == 0 } && bytes.last() == 1
            val uniqueLocal = (bytes[0] and 0xFE) == 0xFC
            val linkLocal = bytes[0] == 0xFE && (bytes[1] and 0xC0) == 0x80
            loopback || uniqueLocal || linkLocal
        }
    }
}
