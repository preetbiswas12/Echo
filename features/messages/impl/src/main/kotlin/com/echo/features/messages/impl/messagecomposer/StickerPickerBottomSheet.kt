/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.messagecomposer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.echo.compound.theme.ElementTheme
import com.echo.features.messages.impl.R
import com.echo.features.messages.impl.sticker.StickerPickerState
import com.echo.features.messages.impl.sticker.model.Sticker
import com.echo.features.messages.impl.sticker.model.StickerPack
import com.echo.libraries.androidutils.ui.hideKeyboard
import com.echo.libraries.designsystem.preview.ElementPreview
import com.echo.libraries.designsystem.preview.PreviewsDayNight
import com.echo.libraries.designsystem.theme.components.Button
import com.echo.libraries.designsystem.theme.components.CircularProgressIndicator
import com.echo.libraries.designsystem.theme.components.ModalBottomSheet
import com.echo.libraries.designsystem.theme.components.Text
import com.echo.libraries.designsystem.theme.components.TextButton
import com.echo.libraries.designsystem.theme.components.TextField
import com.echo.libraries.matrix.api.media.MediaSource
import com.echo.libraries.matrixmedia.api.MediaRequestData
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StickerPickerBottomSheet(
    state: MessageComposerState,
    modifier: Modifier = Modifier,
) {
    val localView = LocalView.current
    var isVisible by rememberSaveable { mutableStateOf(state.stickerPickerState.isVisible) }
    BackHandler(enabled = isVisible) { isVisible = false }
    LaunchedEffect(state.stickerPickerState.isVisible) {
        isVisible = if (state.stickerPickerState.isVisible) {
            localView.hideKeyboard()
            true
        } else {
            false
        }
    }
    LaunchedEffect(isVisible) {
        if (!isVisible) {
            state.eventSink(MessageComposerEvent.DismissStickerPicker)
        }
    }
    if (isVisible) {
        ModalBottomSheet(
            modifier = modifier,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
            onDismissRequest = { isVisible = false },
            scrollable = false,
        ) {
            StickerPickerMenu(state = state)
        }
    }
}

@Composable
private fun StickerPickerMenu(state: MessageComposerState) {
    val stickerPickerState = state.stickerPickerState
    Column(
        modifier = Modifier
            .navigationBarsPadding()
            .imePadding()
            .fillMaxWidth()
            .heightIn(max = 600.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.screen_room_attachment_source_stickers),
            style = ElementTheme.typography.fontBodyMdMedium,
        )
        TextField(
            value = stickerPickerState.searchQuery,
            onValueChange = { state.eventSink(MessageComposerEvent.SearchStickers(it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.screen_room_sticker_picker_search),
            singleLine = true,
        )
        if (stickerPickerState.packs.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stickerPickerState.packs.forEach { pack ->
                    TextButton(
                        text = pack.name,
                        onClick = { state.eventSink(MessageComposerEvent.SelectStickerPack(pack.id)) },
                    )
                }
            }
        }
        when {
            stickerPickerState.isLoadingPacks || stickerPickerState.isLoadingStickers -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            stickerPickerState.loadError -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(text = stringResource(R.string.screen_room_sticker_picker_load_error))
                    Button(
                        text = stringResource(R.string.screen_room_sticker_picker_retry),
                        onClick = { state.eventSink(MessageComposerEvent.RetryStickerLoad) },
                    )
                }
            }
            stickerPickerState.packs.isEmpty() || stickerPickerState.filteredStickers.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = stringResource(R.string.screen_room_sticker_picker_empty))
                }
            }
            else -> {
                // LazyVerticalGrid only composes (and fetches thumbnails for) visible items,
                // which keeps media requests within the server rate limit for large packs.
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(96.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(stickerPickerState.filteredStickers, key = { it.id }) { sticker ->
                        AsyncImage(
                            model = MediaRequestData(
                                source = MediaSource(sticker.mxcUrl),
                                kind = MediaRequestData.Kind.Thumbnail(96, 96),
                            ),
                            contentDescription = sticker.name,
                            contentScale = ContentScale.Crop,
                            // Rate-limited or missing thumbnails render as a blank cell instead of an error.
                            error = ColorPainter(Color.Transparent),
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clickable { state.eventSink(MessageComposerEvent.SendSticker(sticker)) },
                        )
                    }
                }
            }
        }
    }
}

private val stickerPackPreview = StickerPack(
    id = "pack1",
    name = "Cats",
    owner = "@me:echo-server-a4ae.onrender.com",
    createdAt = 0L,
    stickerCount = 2,
)

private val stickerPreview = Sticker(
    id = "sticker1",
    mxcUrl = "mxc://echo-server-a4ae.onrender.com/preview",
    name = "Party cat",
    keywords = listOf("cat", "party"),
    createdAt = 0L,
    createdBy = "@me:echo-server-a4ae.onrender.com",
)

@PreviewsDayNight
@Composable
internal fun StickerPickerBottomSheetLoadingPreview() = ElementPreview(fillMaxSize = true) {
    StickerPickerBottomSheet(
        state = aMessageComposerState(
            stickerPickerState = StickerPickerState(isVisible = true, isLoadingPacks = true),
        ),
    )
}

@PreviewsDayNight
@Composable
internal fun StickerPickerBottomSheetErrorPreview() = ElementPreview(fillMaxSize = true) {
    StickerPickerBottomSheet(
        state = aMessageComposerState(
            stickerPickerState = StickerPickerState(isVisible = true, loadError = true),
        ),
    )
}

@PreviewsDayNight
@Composable
internal fun StickerPickerBottomSheetEmptyPreview() = ElementPreview(fillMaxSize = true) {
    StickerPickerBottomSheet(
        state = aMessageComposerState(
            stickerPickerState = StickerPickerState(isVisible = true),
        ),
    )
}

@PreviewsDayNight
@Composable
internal fun StickerPickerBottomSheetGridPreview() = ElementPreview(fillMaxSize = true) {
    StickerPickerBottomSheet(
        state = aMessageComposerState(
            stickerPickerState = StickerPickerState(
                isVisible = true,
                packs = persistentListOf(stickerPackPreview),
                selectedPackId = stickerPackPreview.id,
                stickers = persistentListOf(stickerPreview),
            ),
        ),
    )
}

@PreviewsDayNight
@Composable
internal fun StickerPickerBottomSheetSearchPreview() = ElementPreview(fillMaxSize = true) {
    StickerPickerBottomSheet(
        state = aMessageComposerState(
            stickerPickerState = StickerPickerState(
                isVisible = true,
                packs = persistentListOf(stickerPackPreview),
                selectedPackId = stickerPackPreview.id,
                stickers = persistentListOf(stickerPreview),
                searchQuery = "zzz",
            ),
        ),
    )
}
