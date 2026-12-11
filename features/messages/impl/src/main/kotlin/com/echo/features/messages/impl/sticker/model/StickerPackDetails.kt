/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.sticker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A sticker pack together with its stickers, as returned by the `GET .../packs/{pack_id}` endpoint.
 */
@Serializable
data class StickerPackDetails(
    val id: String,
    val name: String,
    val description: String? = null,
    val owner: String,
    @SerialName("created_at") val createdAt: Long,
    val stickers: List<Sticker> = emptyList(),
)
