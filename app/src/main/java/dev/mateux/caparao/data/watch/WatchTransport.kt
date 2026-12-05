package dev.mateux.caparao.data.watch

import kotlinx.coroutines.flow.Flow

interface WatchTransport {
    val watches: Flow<List<String>>

    val commands: Flow<String>

    fun send(node: String, path: String, payload: ByteArray)

    fun open(node: String)
}
