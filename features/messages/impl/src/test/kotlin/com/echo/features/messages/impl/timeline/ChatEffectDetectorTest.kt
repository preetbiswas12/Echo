/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.timeline

import com.echo.features.messages.impl.timeline.model.event.aTimelineItemStateEventContent
import com.echo.features.messages.impl.timeline.model.event.aTimelineItemTextContent
import com.echo.libraries.slashcommands.api.ChatEffect
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChatEffectDetectorTest {
    @Test
    fun `returns HEARTS when the body is only the heart emoji`() {
        val item = aTimelineItemEvent(content = aTimelineItemTextContent(body = "💝"))
        assertThat(item.chatEffect()).isEqualTo(ChatEffect.HEARTS)
    }

    @Test
    fun `returns HEARTS when the body contains the heart emoji`() {
        val item = aTimelineItemEvent(content = aTimelineItemTextContent(body = "love you 💝 so much"))
        assertThat(item.chatEffect()).isEqualTo(ChatEffect.HEARTS)
    }

    @Test
    fun `returns null when the body has no heart emoji`() {
        val item = aTimelineItemEvent(content = aTimelineItemTextContent(body = "hello there"))
        assertThat(item.chatEffect()).isNull()
    }

    @Test
    fun `returns null for a plain heart emoji without the ribbon`() {
        val item = aTimelineItemEvent(content = aTimelineItemTextContent(body = "❤️"))
        assertThat(item.chatEffect()).isNull()
    }

    @Test
    fun `returns null for non-text content`() {
        val item = aTimelineItemEvent(content = aTimelineItemStateEventContent())
        assertThat(item.chatEffect()).isNull()
    }
}
