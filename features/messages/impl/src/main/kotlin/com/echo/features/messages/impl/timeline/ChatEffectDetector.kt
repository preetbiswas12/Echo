/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.timeline

import com.echo.features.messages.impl.timeline.model.TimelineItem
import com.echo.features.messages.impl.timeline.model.event.TimelineItemTextContent
import com.echo.libraries.slashcommands.api.ChatEffect
import com.echo.libraries.slashcommands.api.HEART_EMOJI

/**
 * Returns the chat effect triggered by this event, if any.
 * Mirrors the web client, which animates hearts whenever the 💝 emoji appears in a message body.
 */
internal fun TimelineItem.Event.chatEffect(): ChatEffect? {
    val content = content as? TimelineItemTextContent ?: return null
    return if (content.body.contains(HEART_EMOJI)) ChatEffect.HEARTS else null
}
