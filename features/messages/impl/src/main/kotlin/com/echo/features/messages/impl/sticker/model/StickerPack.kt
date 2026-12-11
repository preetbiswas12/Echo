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
 * A sticker pack as returned by the sticker catalog `GET .../packs` endpoint.
 */
@Serializable
data class StickerPack(
    val id: String,
    val name: String,
    val description: String? = null,
    val owner: String,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("sticker_count") val stickerCount: Int,
)
