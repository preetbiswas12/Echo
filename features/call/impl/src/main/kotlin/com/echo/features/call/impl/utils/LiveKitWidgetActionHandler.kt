/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.call.impl.utils

import com.echo.libraries.androidutils.json.JsonProvider
import com.echo.libraries.core.coroutine.CoroutineDispatchers
import com.echo.libraries.core.extensions.runCatchingExceptions
import com.echo.libraries.matrix.api.core.SessionId
import com.echo.libraries.sessionstorage.api.SessionStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber

/**
 * Answers Element Call widget actions natively, without involving the widget driver: the LiveKit RTC
 * actions and the lifecycle notifications that the Rust widget driver rejects as unknown actions.
 */
interface LiveKitWidgetActionHandler {
    /**
     * Handles a [message] received from the Element Call WebView.
     *
     * @param sessionId the session the call belongs to, used to authenticate LiveKit token requests.
     * @param message the raw widget API message sent by the WebView.
     * @return the widget API reply to send back to the WebView, or `null` when [message] is not
     * handled here and should be relayed to the widget driver instead.
     */
    suspend fun handle(sessionId: SessionId, message: String): String?
}

@ContributesBinding(AppScope::class)
class DefaultLiveKitWidgetActionHandler(
    private val sessionStore: SessionStore,
    private val okHttpClient: OkHttpClient,
    private val json: JsonProvider,
    private val dispatchers: CoroutineDispatchers,
) : LiveKitWidgetActionHandler {
    companion object {
        /** MSC4515: asked by Element Call to discover the RTC transports to use. */
        const val ACTION_GET_RTC_TRANSPORTS = "org.matrix.msc4515.get_rtc_transports"

        /** MSC4533: asked by Element Call to mint a LiveKit access token. */
        const val ACTION_GET_LIVEKIT_TOKEN = "org.matrix.msc4533.rtc_livekit_get_token"

        /** Sent by Element Call once it joined the call, so the host knows the call is live. */
        const val ACTION_JOIN = "io.element.join"

        /** Sent by Element Call when the local user leaves the call. */
        const val ACTION_HANGUP = "im.vector.hangup"

        /** Sent by Element Call to close the embedded call. */
        const val ACTION_CLOSE = "io.element.close"

        /** Sent by Element Call when the local audio or video device mute state changes. */
        const val ACTION_DEVICE_MUTE = "io.element.device_mute"

        /** Sent by Element Call to ask the host to keep the screen on while the call is displayed. */
        const val ACTION_SET_ALWAYS_ON_SCREEN = "set_always_on_screen"

        /** The LiveKit Cloud websocket URL of the Echo server deployment. */
        const val LIVEKIT_WSS_URL = "wss://echo-6n67ludd.livekit.cloud"

        // The token endpoint of the Echo server, appended to the session's homeserver URL.
        private const val TOKEN_PATH = "/_matrix/client/unstable/org.echoserver.livekit/token"

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    override suspend fun handle(sessionId: SessionId, message: String): String? {
        val request = runCatchingExceptions { json().parseToJsonElement(message) }
            .getOrNull()
            as? JsonObject
            ?: return null
        val action = request.string("action") ?: return null
        if (request.string("widgetId") == null || request.string("requestId") == null) return null

        val response = when (action) {
            ACTION_GET_RTC_TRANSPORTS -> liveKitTransportResponse()
            ACTION_GET_LIVEKIT_TOKEN -> mintLiveKitToken(sessionId, request)
            ACTION_DEVICE_MUTE -> deviceMuteResponse(request)
            ACTION_SET_ALWAYS_ON_SCREEN -> buildJsonObject { put("success", true) }
            // Element Call only awaits an acknowledgement for these: the host applies the matching
            // side effects itself when it processes the same intercepted message.
            ACTION_JOIN, ACTION_HANGUP, ACTION_CLOSE -> buildJsonObject {}
            else -> return null
        }
        return buildReply(request, response)
    }

    /**
     * Acknowledges the mute state Element Call reports for the local device. Echo keeps no host-side
     * mute state to update, so the reply is empty; the log helps debugging mute issues on device.
     */
    private fun deviceMuteResponse(request: JsonObject): JsonElement {
        val data = request["data"] as? JsonObject
        Timber.d("Element Call device mute state: audio=${data?.string("audio_enabled")}, video=${data?.string("video_enabled")}")
        return buildJsonObject {}
    }

    /**
     * Advertises the Echo LiveKit transport as a direct websocket URL, so Element Call mints its
     * token against the homeserver (csApi) instead of the LiveKit OpenID exchange.
     */
    private fun liveKitTransportResponse(): JsonElement = buildJsonObject {
        put(
            "rtc_transports",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "livekit")
                        put("url", LIVEKIT_WSS_URL)
                    },
                )
            },
        )
    }

    private suspend fun mintLiveKitToken(sessionId: SessionId, request: JsonObject): JsonElement {
        return withContext(dispatchers.io) {
            runCatchingExceptions {
                val session = sessionStore.getSession(sessionId.value)
                    ?: error("No session found for the call")
                val roomId = (request["data"] as? JsonObject)?.string("room_id")
                    ?: error("Missing room_id in the token request")
                // Forward the membership's own id so the homeserver can mint the
                // same LiveKit identity Element Call will use to match this member
                // (backendIdentities). Without it the server derives an opaque
                // identity that Element Call can never match, and no tiles render.
                val memberId = (request["data"] as? JsonObject)?.string("member_id")
                Timber.d("Minting LiveKit token for roomId=$roomId, memberId=$memberId")
                val tokenUrl = session.homeserverUrl.trimEnd('/') + TOKEN_PATH
                val tokenRequest = Request.Builder()
                    .url(tokenUrl)
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .post(
                        buildJsonObject {
                            put("room_id", roomId)
                            if (memberId != null) {
                                put("member_id", memberId)
                            }
                        }.toString().toRequestBody(JSON_MEDIA_TYPE),
                    )
                    .build()
                okHttpClient.newCall(tokenRequest).execute().use { tokenResponse ->
                    if (!tokenResponse.isSuccessful) {
                        error("LiveKit token request failed with HTTP ${tokenResponse.code}")
                    }
                    val payload = tokenResponse.body.string()
                    val accessToken = (runCatchingExceptions { json().parseToJsonElement(payload) }.getOrNull() as? JsonObject)
                        ?.string("access_token")
                        ?: error("LiveKit token response did not contain an access token")
                    buildJsonObject { put("jwt", accessToken) }
                }
            }.getOrElse { failure ->
                // Only the failure message is forwarded, it never contains token material
                Timber.e(failure, "Unable to mint a LiveKit token")
                buildJsonObject {
                    put(
                        "error",
                        buildJsonObject {
                            put("message", failure.message ?: "LiveKit token request failed")
                        },
                    )
                }
            }
        }
    }

    /**
     * Builds a widget API response envelope by echoing the request, as expected by the
     * matrix-widget-api postMessage transport of Element Call.
     */
    private fun buildReply(request: JsonObject, response: JsonElement): String {
        return buildJsonObject {
            put("api", "fromWidget")
            request.string("widgetId")?.let { put("widgetId", it) }
            request.string("requestId")?.let { put("requestId", it) }
            request.string("action")?.let { put("action", it) }
            request["data"]?.let { put("data", it) }
            put("response", response)
        }.toString()
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
