/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.sticker

import com.echo.features.messages.impl.sticker.model.StickerPack
import com.echo.features.messages.impl.sticker.model.StickerPackDetails
import com.echo.libraries.androidutils.json.JsonProvider
import com.echo.libraries.core.coroutine.CoroutineDispatchers
import com.echo.libraries.core.extensions.runCatchingExceptions
import com.echo.libraries.matrix.api.core.SessionId
import com.echo.libraries.sessionstorage.api.SessionStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

@ContributesBinding(AppScope::class)
class DefaultStickerCatalogService(
    private val sessionStore: SessionStore,
    private val okHttpClient: OkHttpClient,
    private val json: JsonProvider,
    private val dispatchers: CoroutineDispatchers,
) : StickerCatalogService {
    override suspend fun getPacks(sessionId: SessionId): Result<List<StickerPack>> {
        return fetch(sessionId, PACKS_PATH) { body ->
            json().decodeFromString<PacksResponse>(body).packs
        }
    }

    override suspend fun getPack(sessionId: SessionId, packId: String): Result<StickerPackDetails> {
        return fetch(sessionId, "$PACKS_PATH/$packId") { body ->
            json().decodeFromString<PackResponse>(body).pack
        }
    }

    private suspend fun <T> fetch(
        sessionId: SessionId,
        path: String,
        parse: (String) -> T,
    ): Result<T> = withContext(dispatchers.io) {
        runCatchingExceptions {
            val session = sessionStore.getSession(sessionId.value)
                ?: error("No session found for the sticker catalog request")
            val url = session.homeserverUrl.trimEnd('/') + path
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    Timber.e("Sticker catalog request failed with HTTP ${response.code} for $path")
                    error("Sticker catalog request failed with HTTP ${response.code}")
                }
                parse(body)
            }
        }
    }

    private companion object {
        const val PACKS_PATH = "/_matrix/client/unstable/org.echoserver.stickers/packs"
    }

    @Serializable
    private data class PacksResponse(val packs: List<StickerPack>)

    @Serializable
    private data class PackResponse(val pack: StickerPackDetails)
}
