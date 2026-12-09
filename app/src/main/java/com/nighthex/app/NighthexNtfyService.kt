package com.nighthex.app

import android.app.Notification
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class NighthexNtfyService : Service() {
    companion object {
        const val EXTRA_TOPIC = "ntfy_topic"
        private const val SERVICE_NOTIFICATION_ID = 9101
        private const val MESSAGE_CHANNEL_ID = "nighthex_messages"
        private const val SERVICE_CHANNEL_ID = "nighthex_connection"
    }

    @Volatile private var running = false
    @Volatile private var listenerGeneration = 0
    @Volatile private var activeTopic: String? = null
    @Volatile private var activeCall: okhttp3.Call? = null
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    override fun onCreate() {
        super.onCreate()
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val topic = intent?.getStringExtra(EXTRA_TOPIC)
            ?.takeIf(NtfyEventPolicy::isValidTopic)
            ?: SessionStore.readNtfyTopic(this)
        if (topic == null || !NtfyEventPolicy.isValidTopic(topic)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = serviceNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
            )
        } else {
            startForeground(SERVICE_NOTIFICATION_ID, notification)
        }

        if (!running || activeTopic != topic) {
            // Invalidate and cancel any previous stream before listening to a new topic.
            running = true
            activeTopic = topic
            val generation = ++listenerGeneration
            activeCall?.cancel()
            thread(name = "NIGHTHEX-ntfy-stream-$generation") {
                listen(topic, generation)
            }
        }
        return START_STICKY
    }

    private fun listen(topic: String, generation: Int) {
        val prefs = getSharedPreferences("nighthex_ntfy", MODE_PRIVATE)
        var since = prefs.getLong("last_event_time", 0L).takeIf { it > 0L }?.toString() ?: "now"
        var lastEventId = prefs.getString("last_event_id", null)

        while (running && generation == listenerGeneration) {
            var callForCurrentIteration: okhttp3.Call? = null
            try {
                val request = Request.Builder()
                    .url("https://ntfy.sh/$topic/json?since=$since")
                    .header("Accept", "application/json")
                    .build()
                val call = client.newCall(request)
                callForCurrentIteration = call
                activeCall = call
                call.execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("ntfy HTTP ${response.code}")
                    val source = response.body?.source() ?: throw IllegalStateException("Empty ntfy stream")
                    while (running && generation == listenerGeneration && !source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        if (line.isBlank()) continue
                        val event = runCatching { JSONObject(line) }.getOrNull() ?: continue
                        val eventType = event.optString("event")
                        val eventTime = event.optLong("time", 0L)
                        val eventId = event.optString("id").ifBlank { eventTime.toString() }
                        if (!NtfyEventPolicy.shouldNotify(eventType, eventId, lastEventId)) continue
                        if (eventTime > 0L) {
                            since = eventTime.toString()
                            prefs.edit().putLong("last_event_time", eventTime).apply()
                        }
                        if (eventId.isNotBlank()) {
                            lastEventId = eventId
                            prefs.edit().putString("last_event_id", eventId).apply()
                        }
                        showMessageNotification(eventId)
                    }
                }
            } catch (_: Exception) {
                if (running && generation == listenerGeneration) {
                    try { Thread.sleep(5000L) } catch (_: InterruptedException) { }
                }
            } finally {
                if (activeCall === callForCurrentIteration) activeCall = null
            }
        }
    }

    private fun showMessageNotification(id: String) {
        val openApp = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            this, 0, openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, MESSAGE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(NtfyEventPolicy.NOTIFICATION_TITLE)
            .setContentText(NtfyEventPolicy.NOTIFICATION_TEXT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        runCatching {
            NotificationManagerCompat.from(this).notify(id.hashCode(), notification)
        }
    }

    private fun serviceNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("NIGHTHEX")
            .setContentText("اتصال اعلان‌ها فعال است")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private fun createChannels() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(MESSAGE_CHANNEL_ID, "پیام‌های NIGHTHEX", NotificationManager.IMPORTANCE_HIGH)
            )
            manager.createNotificationChannel(
                NotificationChannel(SERVICE_CHANNEL_ID, "اتصال اعلان NIGHTHEX", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        running = false
        listenerGeneration++
        activeTopic = null
        activeCall?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
