package io.github.oviron.libconcord.example

import io.github.oviron.libconcord.Concord
import io.github.oviron.libconcord.SessionCallback
import org.json.JSONObject
import java.io.Closeable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** A session with the core: JSON-RPC 2.0 requests and their answers. */
class CoreSession : SessionCallback, Closeable {
    private val pending = ConcurrentHashMap<Long, CompletableFuture<JSONObject>>()
    private val lastId = AtomicLong()
    private val session = Concord.openCallback(this)

    init {
        check(session != 0L) { "The core is not running" }
        call(
            "core.hello",
            JSONObject()
                .put("protocol", JSONObject().put("min", 1).put("max", 1))
                .put("client", JSONObject().put("name", "example").put("version", "1.0")),
        )
    }

    // Runs on a thread of the core: hand the message over and return.
    override fun onMessage(bytes: ByteArray): Boolean {
        val message = JSONObject(String(bytes))
        pending.remove(message.optLong("id"))?.complete(message)
        return true
    }

    /** Sends a request and waits for its result; not for the main thread. */
    fun call(method: String, params: JSONObject = JSONObject()): JSONObject {
        val id = lastId.incrementAndGet()
        val answer = CompletableFuture<JSONObject>()
        pending[id] = answer
        val request = JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method).put("params", params)
        check(Concord.send(session, request.toString().toByteArray()) != 0) { "The session is closed" }
        val message = answer.get(30, TimeUnit.SECONDS)
        message.optJSONObject("error")?.let { error("$method: $it") }
        return message.getJSONObject("result")
    }

    override fun close() = Concord.close(session)
}
