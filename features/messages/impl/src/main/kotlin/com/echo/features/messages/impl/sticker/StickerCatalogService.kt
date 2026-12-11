/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.sticker

import com.echo.features.messages.impl.sticker.model.StickerPack
import com.echo.features.messages.impl.sticker.model.StickerPackDetails
import com.echo.libraries.matrix.api.core.SessionId

/**
 * Client for the Echo server sticker catalog (`org.echoserver.stickers` unstable endpoints).
 * See `docs/sticker-client-integration.md` in the Echo-server repo for the full contract.
 */
interface StickerCatalogService {
    /**
     * Lists all sticker packs in the catalog, newest first.
     *
     * @param sessionId the session to authenticate with.
     */
    suspend fun getPacks(sessionId: SessionId): Result<List<StickerPack>>

    /**
     * Fetches a single pack together with its stickers.
     *
     * @param sessionId the session to authenticate with.
     * @param packId the opaque pack identifier.
     */
    suspend fun getPack(sessionId: SessionId, packId: String): Result<StickerPackDetails>
}
