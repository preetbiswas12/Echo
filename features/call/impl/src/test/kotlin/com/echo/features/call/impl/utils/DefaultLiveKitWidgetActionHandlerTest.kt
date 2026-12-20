/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.call.impl.utils

import com.echo.libraries.androidutils.json.DefaultJsonProvider
import com.echo.libraries.matrix.api.core.SessionId
import com.echo.libraries.sessionstorage.test.InMemorySessionStore
import com.echo.libraries.sessionstorage.test.aSessionData
import com.echo.tests.testutils.testCoroutineDispatchers
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class DefaultLiveKitWidgetActionHandlerTest {
    private lateinit var mockWebServer: MockWebServer

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `handle - rtc transports action returns the Echo LiveKit transport`() = runTest {
        val handler = createHandler()
        val message = """
            {
                "api": "fromWidget",
                "widgetId": "widget1",
                "requestId": "request1",
                "action": "org.matrix.msc4515.get_rtc_transports",
                "data": {}
            }
        """.trimIndent()

        val reply = handler.handle(SESSION_ID, message)

        assertThat(reply).isNotNull()
        val replyJson = Json.parseToJsonElement(reply!!).jsonObject
        assertThat(replyJson["api"]?.jsonPrimitive?.content).isEqualTo("fromWidget")
        assertThat(replyJson["widgetId"]?.jsonPrimitive?.content).isEqualTo("widget1")
        assertThat(replyJson["requestId"]?.jsonPrimitive?.content).isEqualTo("request1")
        assertThat(replyJson["action"]?.jsonPrimitive?.content).isEqualTo("org.matrix.msc4515.get_rtc_transports")
        assertThat(replyJson["data"]).isEqualTo(Json.parseToJsonElement("{}"))
        val transports = replyJson.getValue("response").jsonObject.getValue("rtc_transports").jsonArray
        assertThat(transports).hasSize(1)
        val transport = transports.first().jsonObject
        assertThat(transport["type"]?.jsonPrimitive?.content).isEqualTo("livekit")
        assertThat(transport["url"]?.jsonPrimitive?.content).isEqualTo("wss://echo-6n67ludd.livekit.cloud")

        // The transport discovery never contacts any server
        assertThat(mockWebServer.requestCount).isEqualTo(0)
    }

    @Test
    fun `handle - livekit token action mints a token from the Echo server`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"access_token":"aJwt","url":"wss://echo-6n67ludd.livekit.cloud","room":"aRoom","identity":"anIdentity","expires_at":1700000000}"""
                ),
        )
        val handler = createHandler()
        val message = """
            {
                "api": "fromWidget",
                "widgetId": "widget1",
                "requestId": "request2",
                "action": "org.matrix.msc4533.rtc_livekit_get_token",
                "data": {"room_id": "!aRoom:server.org", "url": "wss://echo-6n67ludd.livekit.cloud"}
            }
        """.trimIndent()

        val reply = handler.handle(SESSION_ID, message)

        assertThat(reply).isNotNull()
        val replyJson = Json.parseToJsonElement(reply!!).jsonObject
        assertThat(replyJson["api"]?.jsonPrimitive?.content).isEqualTo("fromWidget")
        assertThat(replyJson["widgetId"]?.jsonPrimitive?.content).isEqualTo("widget1")
        assertThat(replyJson["requestId"]?.jsonPrimitive?.content).isEqualTo("request2")
        assertThat(replyJson["action"]?.jsonPrimitive?.content).isEqualTo("org.matrix.msc4533.rtc_livekit_get_token")
        assertThat(replyJson.getValue("response").jsonObject.getValue("jwt").jsonPrimitive.content).isEqualTo("aJwt")

        val request = mockWebServer.takeRequest()
        assertThat(request.path).isEqualTo("/_matrix/client/unstable/org.echoserver.livekit/token")
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer anAccessToken")
        val requestBody = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertThat(requestBody.getValue("room_id").jsonPrimitive.content).isEqualTo("!aRoom:server.org")
    }

    @Test
    fun `handle - livekit token action returns an error when the server rejects the request`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"errcode":"M_UNKNOWN","error":"Invalid token"}"""),
        )
        val handler = createHandler()
        val message = """
            {
                "api": "fromWidget",
                "widgetId": "widget1",
                "requestId": "request3",
                "action": "org.matrix.msc4533.rtc_livekit_get_token",
                "data": {"room_id": "!aRoom:server.org"}
            }
        """.trimIndent()

        val reply = handler.handle(SESSION_ID, message)

        assertThat(reply).isNotNull()
        val replyJson = Json.parseToJsonElement(reply!!).jsonObject
        val error = replyJson.getValue("response").jsonObject.getValue("error").jsonObject
        assertThat(error.getValue("message").jsonPrimitive.content).contains("401")
        // The token itself is never part of the reply
        assertThat(reply).doesNotContain("aJwt")
    }

    @Test
    fun `handle - Element Call lifecycle actions are acknowledged with an empty response`() = runTest {
        val handler = createHandler()
        val actions = listOf(
            "io.element.join",
            "im.vector.hangup",
            "io.element.close",
            "io.element.device_mute",
        )

        for ((index, action) in actions.withIndex()) {
            val message = """{"api":"fromWidget","widgetId":"widget1","requestId":"request$index","action":"$action","data":{}}"""

            val reply = handler.handle(SESSION_ID, message)

            assertThat(reply).isNotNull()
            val replyJson = Json.parseToJsonElement(reply!!).jsonObject
            assertThat(replyJson["api"]?.jsonPrimitive?.content).isEqualTo("fromWidget")
            assertThat(replyJson["widgetId"]?.jsonPrimitive?.content).isEqualTo("widget1")
            assertThat(replyJson["requestId"]?.jsonPrimitive?.content).isEqualTo("request$index")
            assertThat(replyJson["action"]?.jsonPrimitive?.content).isEqualTo(action)
            assertThat(replyJson.getValue("response").jsonObject).isEmpty()
        }

        // These actions are answered without contacting any server
        assertThat(mockWebServer.requestCount).isEqualTo(0)
    }

    @Test
    fun `handle - set_always_on_screen action reports success`() = runTest {
        val handler = createHandler()
        val message = """
            {
                "api": "fromWidget",
                "widgetId": "widget1",
                "requestId": "request5",
                "action": "set_always_on_screen",
                "data": {"value": true}
            }
        """.trimIndent()

        val reply = handler.handle(SESSION_ID, message)

        assertThat(reply).isNotNull()
        val replyJson = Json.parseToJsonElement(reply!!).jsonObject
        assertThat(replyJson["action"]?.jsonPrimitive?.content).isEqualTo("set_always_on_screen")
        // Element Call reads response.success to know whether the screen will stay on
        assertThat(replyJson.getValue("response").jsonObject.getValue("success").jsonPrimitive.content).isEqualTo("true")

        assertThat(mockWebServer.requestCount).isEqualTo(0)
    }

    @Test
    fun `handle - delayed leave and other widget actions are not handled`() = runTest {
        val handler = createHandler()
        val actions = listOf(
            "org.matrix.msc4533.rtc_livekit_delegate_delayed_leave",
            "supported_api_versions",
            "capabilities",
            "send_event",
        )

        for (action in actions) {
            val message = """{"api":"fromWidget","widgetId":"1","requestId":"1","action":"$action"}"""
            assertThat(handler.handle(SESSION_ID, message)).isNull()
        }
    }

    @Test
    fun `handle - malformed messages and incomplete envelopes are not handled`() = runTest {
        val handler = createHandler()

        assertThat(handler.handle(SESSION_ID, "not json")).isNull()
        assertThat(handler.handle(SESSION_ID, """{"action":"org.matrix.msc4515.get_rtc_transports"}""")).isNull()
        assertThat(handler.handle(SESSION_ID, """{"widgetId":"1","requestId":"1"}""")).isNull()
    }

    private fun TestScope.createHandler(): DefaultLiveKitWidgetActionHandler {
        val session = aSessionData(sessionId = SESSION_ID.value)
            .copy(homeserverUrl = mockWebServer.url("/").toString().trimEnd('/'))
        val sessionStore = InMemorySessionStore(listOf(session))
        return DefaultLiveKitWidgetActionHandler(
            sessionStore = sessionStore,
            okHttpClient = OkHttpClient(),
            json = DefaultJsonProvider(),
            dispatchers = testCoroutineDispatchers(),
        )
    }

    private companion object {
        val SESSION_ID = SessionId("@alice:server.org")
    }
}
