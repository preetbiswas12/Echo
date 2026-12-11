/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.messagecomposer

import androidx.compose.runtime.Stable
import com.echo.features.messages.impl.sticker.StickerPickerState
import com.echo.libraries.architecture.AsyncAction
import com.echo.libraries.textcomposer.mentions.ResolvedSuggestion
import com.echo.libraries.textcomposer.model.MessageComposerMode
import com.echo.libraries.textcomposer.model.TextEditorState
import io.element.android.wysiwyg.display.TextDisplay
import kotlinx.collections.immutable.ImmutableList

@Stable
data class MessageComposerState(
    val textEditorState: TextEditorState,
    val isFullScreen: Boolean,
    val mode: MessageComposerMode,
    val isInThreadTimeline: Boolean,
    val showAttachmentSourcePicker: Boolean,
    val showTextFormatting: Boolean,
    val canShareLocation: Boolean,
    val suggestions: ImmutableList<ResolvedSuggestion>,
    val resolveMentionDisplay: (String, String) -> TextDisplay,
    val resolveAtRoomMentionDisplay: () -> TextDisplay,
    val slashCommandAction: AsyncAction<Unit>,
    val stickerPickerState: StickerPickerState,
    val eventSink: (MessageComposerEvent) -> Unit,
)
