/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.call.impl.utils

import android.content.Context
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import com.echo.libraries.core.extensions.runCatchingExceptions
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves the embedded Element Call assets like [WebViewAssetLoader.AssetsPathHandler], but patches
 * the JavaScript bundles on the fly so that calls can use the Echo LiveKit deployment
 * (see [ElementCallAssetPatcher]).
 */
class ElementCallAssetsPathHandler(context: Context) : WebViewAssetLoader.PathHandler {
    private data class ServedAsset(
        val mimeType: String?,
        val encoding: String?,
        val bytes: ByteArray,
    ) {
        fun toWebResourceResponse() = WebResourceResponse(mimeType, encoding, bytes.inputStream())
    }

    private val delegate = WebViewAssetLoader.AssetsPathHandler(context)
    private val servedAssets = ConcurrentHashMap<String, ServedAsset>()

    override fun handle(path: String): WebResourceResponse? {
        if (!isElementCallScript(path)) {
            return delegate.handle(path)
        }

        servedAssets[path]?.let { asset -> return asset.toWebResourceResponse() }

        val response = delegate.handle(path) ?: return null
        val originalBytes = runCatchingExceptions { response.data?.use { it.readBytes() } }
            .getOrNull()
            ?: return response
        val content = String(originalBytes, Charsets.UTF_8)
        val patchedContent = ElementCallAssetPatcher.patch(path, content)
        val bytes = if (patchedContent != content) {
            patchedContent.toByteArray(Charsets.UTF_8)
        } else {
            originalBytes
        }
        return ServedAsset(response.mimeType, response.encoding, bytes)
            .also { servedAssets[path] = it }
            .toWebResourceResponse()
    }

    companion object {
        private const val ELEMENT_CALL_PATH_PREFIX = "element-call/"
        private const val JS_EXTENSION = ".js"

        /**
         * WebViewAssetLoader strips the registered "/" prefix before calling [handle], so paths
         * arrive without a leading slash (e.g. "element-call/assets/index.js"). Normalise before
         * matching so the patch decision does not depend on that detail; the original [path] is
         * still passed to the delegate unchanged.
         */
        internal fun isElementCallScript(path: String): Boolean {
            val normalizedPath = path.trimStart('/')
            return normalizedPath.startsWith(ELEMENT_CALL_PATH_PREFIX) && normalizedPath.endsWith(JS_EXTENSION)
        }
    }
}
