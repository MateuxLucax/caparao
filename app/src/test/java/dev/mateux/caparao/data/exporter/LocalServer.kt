package dev.mateux.caparao.data.exporter

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import java.net.InetSocketAddress
import java.util.Collections

class ReceivedRequest(val method: String, val path: String, val headers: Map<String, String>, val body: String) {
    val json: JSONObject get() = JSONObject(body)
}

class LocalServer(var respond: (HttpExchange, ReceivedRequest) -> Int = { _, _ -> 201 }) : AutoCloseable {
    val requests: MutableList<ReceivedRequest> = Collections.synchronizedList(mutableListOf())

    var replyBody: String? = null

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            val request = ReceivedRequest(
                exchange.requestMethod,
                exchange.requestURI.path,
                exchange.requestHeaders.entries.associate { it.key.lowercase() to it.value.first() },
                exchange.requestBody.readBytes().decodeToString(),
            )
            requests += request
            try {
                val code = respond(exchange, request)
                val reply = (replyBody ?: """{"status": $code}""").toByteArray()
                exchange.sendResponseHeaders(code, reply.size.toLong())
                exchange.responseBody.write(reply)
            } catch (_: Exception) {
            } finally {
                exchange.close()
            }
        }
        start()
    }

    val url = "http://127.0.0.1:${server.address.port}"

    fun status(code: Int) {
        respond = { _, _ -> code }
    }

    override fun close() = server.stop(0)
}
