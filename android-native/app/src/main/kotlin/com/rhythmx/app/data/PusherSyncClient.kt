package com.rhythmx.app.data

import com.rhythmx.app.BuildConfig
import com.rhythmx.app.model.ChatMessageItem
import com.rhythmx.app.model.PartySyncEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Pure Kotlin OkHttp WebSocket speaking Pusher Protocol 7 for RhythmX Party Sync rooms
 * (`private-party-<roomId>` authenticated via `/api/pusher/auth`).
 */
class PusherSyncClient(
  private val api: RhythmXApi,
  private val onSyncReceived: (PartySyncEvent) -> Unit,
  private val onReactionReceived: (String) -> Unit,
  private val onChatReceived: (ChatMessageItem) -> Unit,
  private val onPartyEnded: () -> Unit,
  private val onConnectionState: (Boolean, String?) -> Unit,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var webSocket: WebSocket? = null
  private var heartbeatJob: Job? = null
  private var reconnectJob: Job? = null
  private var activeRoomId: String? = null
  private var activeJoinToken: String? = null
  private var activeAuthToken: String? = null
  @Volatile
  private var isChannelSubscribed = false
  private var retryDelayMs = 1500L

  fun connect(roomId: String, joinToken: String? = null, authToken: String? = null) {
    val key = BuildConfig.PUSHER_KEY.trim()
    val cluster = BuildConfig.PUSHER_CLUSTER.trim().ifBlank { "ap2" }
    activeRoomId = roomId.trim()
    activeJoinToken = joinToken?.trim()?.takeIf { it.isNotBlank() }
    activeAuthToken = authToken?.trim()?.takeIf { it.isNotBlank() }
    if (key.isBlank()) {
      onConnectionState(false, "Pusher key unavailable; falling back to REST sync.")
      return
    }
    retryDelayMs = 1500L
    openSocket(key, cluster, activeRoomId!!)
  }

  fun disconnect() {
    activeRoomId = null
    activeJoinToken = null
    activeAuthToken = null
    isChannelSubscribed = false
    heartbeatJob?.cancel()
    reconnectJob?.cancel()
    webSocket?.close(1000, "Leaving party")
    webSocket = null
    onConnectionState(false, null)
  }

  fun sendClientSync(event: PartySyncEvent) {
    val room = activeRoomId ?: return
    if (!isChannelSubscribed) return
    val dataJson = api.json.encodeToString(PartySyncEvent.serializer(), event)
    val envelope = buildJsonObject {
      put("event", "client-sync")
      put("channel", "private-party-$room")
      put("data", api.json.parseToJsonElement(dataJson))
    }.toString()
    webSocket?.send(envelope)
  }

  fun sendReaction(emoji: String) {
    val room = activeRoomId ?: return
    if (!isChannelSubscribed) return
    val envelope = buildJsonObject {
      put("event", "client-reaction")
      put("channel", "private-party-$room")
      put("data", buildJsonObject { put("emoji", emoji) })
    }.toString()
    webSocket?.send(envelope)
  }

  fun sendChat(author: String, text: String) {
    val room = activeRoomId ?: return
    if (!isChannelSubscribed) return
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    val id = UUID.randomUUID().toString().take(8)
    val envelope = buildJsonObject {
      put("event", "client-chat")
      put("channel", "private-party-$room")
      put("data", buildJsonObject {
        put("id", id)
        put("author", author)
        put("text", text)
        put("time", time)
      })
    }.toString()
    webSocket?.send(envelope)
  }

  private fun openSocket(key: String, cluster: String, roomId: String) {
    heartbeatJob?.cancel()
    webSocket?.cancel()
    isChannelSubscribed = false

    val wsUrl =
      "wss://ws-$cluster.pusher.com/app/$key?protocol=7&client=android-rhythmx&version=2.0.0&flash=false"
    val req = Request.Builder().url(wsUrl).build()

    webSocket = api.httpClient.newWebSocket(req, object : WebSocketListener() {
      override fun onOpen(webSocket: WebSocket, response: Response) {
        retryDelayMs = 1500L
        heartbeatJob = scope.launch {
          while (isActive) {
            delay(25_000L)
            webSocket.send("""{"event":"pusher:ping","data":{}}""")
          }
        }
      }

      override fun onMessage(webSocket: WebSocket, text: String) {
        handleFrame(webSocket, roomId, text)
      }

      override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        isChannelSubscribed = false
        onConnectionState(false, t.message)
        scheduleReconnect(key, cluster, roomId)
      }

      override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        isChannelSubscribed = false
        if (activeRoomId == roomId && code != 1000) {
          scheduleReconnect(key, cluster, roomId)
        }
      }
    })
  }

  private fun scheduleReconnect(key: String, cluster: String, roomId: String) {
    if (activeRoomId != roomId) return
    reconnectJob?.cancel()
    reconnectJob = scope.launch {
      delay(retryDelayMs)
      retryDelayMs = (retryDelayMs * 2).coerceAtMost(12_000L)
      if (activeRoomId == roomId) openSocket(key, cluster, roomId)
    }
  }

  private fun handleFrame(ws: WebSocket, roomId: String, raw: String) {
    val root = runCatching { api.json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
    val eventName = root["event"]?.jsonPrimitive?.content ?: return
    val dataObj = unwrapDataObject(root["data"])

    when (eventName) {
      "pusher:connection_established" -> {
        val socketId = dataObj?.get("socket_id")?.jsonPrimitive?.content ?: return
        scope.launch {
          runCatching {
            val channel = "private-party-$roomId"
            val authSig = api.authenticatePusherChannel(
              socketId = socketId,
              channelName = channel,
              joinToken = activeJoinToken,
              authToken = activeAuthToken,
            )
            val subMsg = buildJsonObject {
              put("event", "pusher:subscribe")
              put("data", buildJsonObject {
                put("auth", authSig)
                put("channel", channel)
              })
            }.toString()
            ws.send(subMsg)
          }.onFailure { err ->
            onConnectionState(false, err.message)
          }
        }
      }

      "pusher_internal:subscription_succeeded" -> {
        isChannelSubscribed = true
        onConnectionState(true, null)
      }

      "sync", "client-sync" -> {
        if (dataObj != null) {
          runCatching {
            api.json.decodeFromJsonElement(PartySyncEvent.serializer(), dataObj)
          }.onSuccess(onSyncReceived)
        }
      }

      "client-reaction" -> {
        val emoji = dataObj?.get("emoji")?.jsonPrimitive?.content
        if (!emoji.isNullOrBlank()) onReactionReceived(emoji)
      }

      "client-chat" -> {
        if (dataObj != null) {
          val msg = ChatMessageItem(
            id = dataObj["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString(),
            sender = "peer",
            author = dataObj["author"]?.jsonPrimitive?.content ?: "Guest",
            text = dataObj["text"]?.jsonPrimitive?.content.orEmpty(),
            time = dataObj["time"]?.jsonPrimitive?.content.orEmpty(),
          )
          if (msg.text.isNotBlank()) onChatReceived(msg)
        }
      }

      "party-ended" -> onPartyEnded()
    }
  }

  private fun unwrapDataObject(element: JsonElement?): JsonObject? {
    if (element == null) return null
    return when (element) {
      is JsonObject -> element
      is JsonPrimitive -> runCatching {
        api.json.parseToJsonElement(element.content).jsonObject
      }.getOrNull()
      else -> null
    }
  }
}
