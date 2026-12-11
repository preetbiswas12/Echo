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
 * A single sticker inside a pack, as returned by the `GET .../packs/{pack_id}` endpoint.
 */
@Serializable
data class Sticker(
    val id: String,
    @SerialName("mxc_url") val mxcUrl: String,
    val name: String? = null,
    val keywords: List<String> = emptyList(),
    @SerialName("created_at") val createdAt: Long,
    @SerialName("created_by") val createdBy: String,
)
