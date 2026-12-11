/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.call.impl.utils

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ElementCallAssetsPathHandlerTest {
    @Test
    fun `isElementCallScript - matches the prefix-stripped path delivered by WebViewAssetLoader`() {
        // WebViewAssetLoader strips the registered "/" prefix, so handle() receives this form
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("element-call/assets/index-DqpE_3B_.js")).isTrue()
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("element-call/assets/IndexedDBWorker-BPz05kYz.js")).isTrue()
    }

    @Test
    fun `isElementCallScript - matches a path with a leading slash`() {
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("/element-call/assets/index-DqpE_3B_.js")).isTrue()
    }

    @Test
    fun `isElementCallScript - does not match non-script element call assets`() {
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("element-call/index.html")).isFalse()
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("element-call/assets/styles.css")).isFalse()
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("element-call/assets/index-DqpE_3B_.js.map")).isFalse()
    }

    @Test
    fun `isElementCallScript - does not match scripts outside element-call`() {
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("other/assets/index.js")).isFalse()
        assertThat(ElementCallAssetsPathHandler.isElementCallScript("foo-element-call/assets/index.js")).isFalse()
    }
}
