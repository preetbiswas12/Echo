/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.call.impl.utils

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ElementCallAssetPatcherTest {
    @Test
    fun `patch - disables per-participant encryption while keeping the shared key branch`() {
        val content = "i?{kind:qk.SHARED_KEY,secret:i}:a.hasEncryptionStateEvent()?{kind:qk.PER_PARTICIPANT}:{kind:qk.NONE}:{kind:qk.NONE}"

        val patched = ElementCallAssetPatcher.patch("index.js", content)

        assertThat(patched).isEqualTo("i?{kind:qk.SHARED_KEY,secret:i}:{kind:qk.NONE}:{kind:qk.NONE}")
    }

    @Test
    fun `patch - upgrades the media key size to 32 bytes in the main bundle`() {
        val content = "before generateRandomKey(){let e=new Uint8Array(16);return globalThis.crypto.getRandomValues(e),e} after"

        val patched = ElementCallAssetPatcher.patch("indexeddb-crypto-store.js", content)

        assertThat(patched).isEqualTo("before generateRandomKey(){let e=new Uint8Array(32);return globalThis.crypto.getRandomValues(e),e} after")
    }

    @Test
    fun `patch - upgrades the media key size to 32 bytes in the worker bundle`() {
        val content = "before generateRandomKey(){let e=/* @__PURE__ */ new Uint8Array(16);return globalThis.crypto.getRandomValues(e),e} after"

        val patched = ElementCallAssetPatcher.patch("IndexedDBWorker.js", content)

        assertThat(
            patched
        ).isEqualTo("before generateRandomKey(){let e=/* @__PURE__ */ new Uint8Array(32);return globalThis.crypto.getRandomValues(e),e} after")
    }

    @Test
    fun `patch - also accepts Echo participant identities when matching remote participants`() {
        val content = "t.getParticipantsForTransport(e).filter(e=>n.includes(e.identity))"

        val patched = ElementCallAssetPatcher.patch("index.js", content)

        assertThat(patched).isEqualTo(
            "t.getParticipantsForTransport(e).filter(e=>n.includes(e.identity)||/^[0-9a-f]{32}$/.test(e.identity))"
        )
    }

    @Test
    fun `patch - also accepts Echo identities for data-packet senders`() {
        val content = "let r=v.value.find(t=>t.backendIdentities.includes(e));"

        val patched = ElementCallAssetPatcher.patch("index.js", content)

        assertThat(patched).isEqualTo(
            "let r=v.value.find(t=>t.backendIdentities.includes(e)||/^[0-9a-f]{32}$/.test(e));"
        )
    }

    @Test
    fun `patch - applies state events received as widget send_event to room state`() {
        val content = "await this.syncApi.injectRoomEvents(this.room,void 0,[],[t]);this.emit(lr.Event,t)"

        val patched = ElementCallAssetPatcher.patch("index.js", content)

        assertThat(patched).isEqualTo(
            "await this.syncApi.injectRoomEvents(this.room,void 0,t.isState()?[t]:[],[t]);this.emit(lr.Event,t)"
        )
    }

    @Test
    fun `patch - leaves content without any matching pattern untouched`() {
        val content = "console.log('nothing to patch here')"

        val patched = ElementCallAssetPatcher.patch("other.js", content)

        assertThat(patched).isEqualTo(content)
    }

    @Test
    fun `patch - leaves content untouched when a pattern's target code changed shape`() {
        // The marker is present so the rule's target code exists, but the exact pattern drifted
        val content = "return a.hasEncryptionStateEvent() ? encrypted : unencrypted"

        val patched = ElementCallAssetPatcher.patch("index.js", content)

        assertThat(patched).isEqualTo(content)
    }
}
