/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.sticker

import androidx.compose.runtime.Stable
import com.echo.features.messages.impl.sticker.model.Sticker
import com.echo.features.messages.impl.sticker.model.StickerPack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * UI state of the sticker picker bottom sheet.
 *
 * The catalog is loaded from the Echo server (global sticker packs, see
 * [StickerCatalogService]); keyword search is a client-side filter on the
 * currently selected pack's stickers.
 */
@Stable
data class StickerPickerState(
    val isVisible: Boolean = false,
    val packs: ImmutableList<StickerPack> = persistentListOf(),
    val isLoadingPacks: Boolean = false,
    val loadError: Boolean = false,
    val selectedPackId: String? = null,
    val stickers: ImmutableList<Sticker> = persistentListOf(),
    val isLoadingStickers: Boolean = false,
    val searchQuery: String = "",
) {
    /**
     * Stickers of the selected pack matching [searchQuery] (case-insensitive
     * substring match on the sticker name and keywords).
     */
    val filteredStickers: ImmutableList<Sticker>
        get() {
            if (searchQuery.isBlank()) return stickers
            val query = searchQuery.trim().lowercase()
            return stickers.filter { sticker ->
                sticker.name?.lowercase()?.contains(query) == true ||
                    sticker.keywords.any { it.lowercase().contains(query) }
            }.toImmutableList()
        }

    companion object {
        val Hidden = StickerPickerState()
    }
}
