package com.nighthex.app

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight Supabase Realtime Postgres Changes subscriber.
 * A low-frequency REST refresh remains the recovery path if Realtime is unavailable.
 */
class RealtimeMessageSubscription(
    private val accessToken: String,
    private val table: String,
    private val filterColumn: String,
    private val filterValue: String,
    private val onChange: () -> Unit
) : AutoCloseable {
    private val handler = Handler(Looper.getMainLooper())
    private val closed = AtomicBoolean(false)
    private val refs = AtomicLong(1L)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var retryAttempt = 0

    private val heartbeat = object : Runnable {
        override fun run() {
            if (closed.get()) return
            val ref = refs.getAndIncrement().toString()
            socket?.send(JSONObject()
                .put("topic", "phoenix")
                .put("event", "heartbeat")
                .put("payload", JSONObject())
                .put("ref", ref)
                .toString())
            handler.postDelayed(this, 20_000L)
        }
    }

    private val reconnect = Runnable { connect() }

    fun start() {
        if (!closed.get()) connect()
    }

    private fun connect() {
        if (closed.get()) return
        val encodedKey = URLEncoder.encode(SupabaseConfig.PUBLISHABLE_KEY, "UTF-8")
        val url = "${SupabaseConfig.URL}/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (closed.get()) {
                    webSocket.close(1000, "screen closed")
                    return
                }
                socket = webSocket
                val filter = "$filterColumn=eq.$filterValue"
                val selectedColumns = if (table == "messages") {
                    JSONArray().put("id").put("conversation_id").put("sender_id").put("created_at")
                } else {
                    JSONArray().put("id").put("channel_id").put("author_id").put("created_at")
                }
                val changes = JSONArray().put(
                    JSONObject()
                        .put("event", "*")
                        .put("schema", "public")
                        .put("table", table)
                        .put("filter", filter)
                        .put("select", selectedColumns)
                )
                val config = JSONObject()
                    .put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("enabled", false))
                    .put("postgres_changes", changes)
                    .put("private", false)
                val payload = JSONObject()
                    .put("config", config)
                    .put("access_token", accessToken)
                val joinRef = refs.getAndIncrement().toString()
                webSocket.send(
                    JSONObject()
                        .put("topic", "realtime:nighthex:$table:$filterValue")
                        .put("event", "phx_join")
                        .put("payload", payload)
                        .put("ref", joinRef)
                        .put("join_ref", joinRef)
                        .toString()
                )
                handler.removeCallbacks(heartbeat)
                handler.postDelayed(heartbeat, 20_000L)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (closed.get()) return
                val message = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (message.optString("event")) {
                    "postgres_changes" -> onChange()
                    "system" -> {
                        val payload = message.optJSONObject("payload")
                        if (payload?.optString("status") == "error") onChange()
                    }
                    "phx_reply" -> {
                        val payload = message.optJSONObject("payload")
                        when (payload?.optString("status")) {
                            "ok" -> retryAttempt = 0
                            "error" -> scheduleReconnect()
                        }
                    }
                    "phx_error", "phx_close" -> scheduleReconnect()
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!closed.get()) scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!closed.get()) scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (closed.get()) return
        handler.removeCallbacks(heartbeat)
        handler.removeCallbacks(reconnect)
        val previousSocket = socket
        socket = null
        previousSocket?.close(1000, "reconnecting")
        val delays = longArrayOf(1_000L, 2_000L, 5_000L, 10_000L)
        val delay = delays[retryAttempt.coerceAtMost(delays.lastIndex)]
        retryAttempt = (retryAttempt + 1).coerceAtMost(delays.lastIndex)
        handler.postDelayed(reconnect, delay)
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        handler.removeCallbacks(heartbeat)
        handler.removeCallbacks(reconnect)
        socket?.close(1000, "screen closed")
        socket = null
        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
    }
}
