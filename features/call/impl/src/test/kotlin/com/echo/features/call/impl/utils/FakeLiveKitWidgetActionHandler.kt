/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.call.impl.utils

import com.echo.libraries.matrix.api.core.SessionId

class FakeLiveKitWidgetActionHandler : LiveKitWidgetActionHandler {
    val handledMessages = mutableListOf<String>()

    /** Result returned for each handled message, `null` means the message is not handled. */
    var handleResult: (String) -> String? = { null }

    override suspend fun handle(sessionId: SessionId, message: String): String? {
        handledMessages += message
        return handleResult(message)
    }
}
