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

class FakeStickerCatalogService(
    var packsResult: Result<List<StickerPack>> = Result.success(emptyList()),
    var packDetailsResult: Result<StickerPackDetails> = Result.success(
        StickerPackDetails(
            id = "pack_id",
            name = "Fake pack",
            owner = "@me:echo-server-a4ae.onrender.com",
            createdAt = 0L,
        )
    ),
) : StickerCatalogService {
    override suspend fun getPacks(sessionId: SessionId): Result<List<StickerPack>> = packsResult

    override suspend fun getPack(sessionId: SessionId, packId: String): Result<StickerPackDetails> = packDetailsResult
}
