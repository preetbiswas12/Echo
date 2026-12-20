/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.call.impl.utils

import timber.log.Timber

/**
 * Patches the JavaScript assets of the embedded Element Call so that calls can connect to the
 * Echo LiveKit deployment: participant matching and data-packet senders accept Echo's identity
 * format, and per-participant media E2EE is kept off because Echo's LiveKit identities cannot be
 * matched to the media keys Element Call derives for them.
 *
 * The rules target the minified bundles shipped by `element-call-embedded` and are applied
 * only when their exact pattern is found, so an updated bundle never breaks asset serving.
 */
object ElementCallAssetPatcher {
    private data class Rule(
        /** Human readable name, used for logging. */
        val name: String,
        /** The exact minified code to replace. */
        val find: String,
        /** The code to replace it with. */
        val replace: String,
        /**
         * Substring indicating the rule's target code is present. Used to warn when the rule
         * could not be applied, i.e. when the embedded assets changed shape.
         */
        val marker: String,
    )

    // Element Call would otherwise turn per-participant media E2EE on for every call. Echo's
    // /livekit/token mints LiveKit identities as 32 lowercase hex chars
    // (sha256(masterKey || room || userId)), while Element Call indexes media keys under the
    // MSC4195 base64 identity (unpadded sha256(JSON.stringify([userId, memberId]))) — the two
    // never match, so every frame fails to decrypt (MissingKey) and no audio/video ever reaches
    // a tile. Forcing the gate to NONE means no keys are exchanged at all and media flows
    // unencrypted at the application layer (LiveKit still protects transport with DTLS-SRTP).
    // The SHARED_KEY (password) branch of the original condition stays untouched.
    private val disableMediaEncryption = Rule(
        name = "disable per-participant media encryption",
        find = "a.hasEncryptionStateEvent()?{kind:qk.PER_PARTICIPANT}:{kind:qk.NONE}",
        replace = "{kind:qk.NONE}",
        marker = "hasEncryptionStateEvent",
    )

    // Media E2EE keys must be 32 bytes, but Element Call ships a 16-byte key generator.
    private val mediaKeySizeMainBundle = Rule(
        name = "32-byte media key (main bundle)",
        find = "generateRandomKey(){let e=new Uint8Array(16);return globalThis.crypto.getRandomValues(e),e}",
        replace = "generateRandomKey(){let e=new Uint8Array(32);return globalThis.crypto.getRandomValues(e),e}",
        marker = "generateRandomKey(){let e=new Uint8Array(16)",
    )

    private val mediaKeySizeWorkerBundle = Rule(
        name = "32-byte media key (worker bundle)",
        find = "generateRandomKey(){let e=/* @__PURE__ */ new Uint8Array(16);return globalThis.crypto.getRandomValues(e),e}",
        replace = "generateRandomKey(){let e=/* @__PURE__ */ new Uint8Array(32);return globalThis.crypto.getRandomValues(e),e}",
        marker = "generateRandomKey(){let e=/* @__PURE__ */ new Uint8Array(16)",
    )

    // The Echo server derives LiveKit participant identities as the first 16 bytes of
    // SHA-256(masterKey || livekitRoom || userId), hex-encoded — a server secret no client can
    // recompute from the membership event. Stock Element Call instead expects the MSC4195
    // identity (base64url of SHA-256([userId, memberId])) and filters remote participants by it,
    // so Echo participants would never be matched to a tile. Also accept the Echo identity
    // format (32 lowercase hex chars) when matching participants to members.
    private val acceptEchoParticipantIdentities = Rule(
        name = "accept Echo participant identities",
        find = ".filter(e=>n.includes(e.identity))",
        replace = ".filter(e=>n.includes(e.identity)||/^[0-9a-f]{32}$/.test(e.identity))",
        marker = "LiveKit participant missing",
    )

    // LiveKit data packets (reactions, hand raise, media state) are tagged with the sender's
    // LiveKit identity. Echo participants are 32 lowercase hex chars, which never appear in a
    // member's MSC4195 backendIdentities, so every packet was dropped as "not a member" and the
    // remote side never saw state changes. Accept Echo identities here as well.
    private val acceptEchoDataSenders = Rule(
        name = "accept Echo data senders",
        find = "v.value.find(t=>t.backendIdentities.includes(e))",
        replace = "v.value.find(t=>t.backendIdentities.includes(e)||/^[0-9a-f]{32}$/.test(e))",
        marker = "backendIdentities.includes(e)",
    )

    // Element Call's widget-mode client relies on the host widget driver to sync room state. When
    // the driver advertises org.matrix.msc2762_update_state, live events received through
    // `send_event` are injected into the room with an empty state-after array, so state events such
    // as org.matrix.msc3401.call.member never reach currentState (they only land in the timeline).
    // MatrixRTC then sees zero memberships and shows no participant tiles, even though LiveKit is
    // connected. Pass state events as the state-after array so they update currentState while still
    // being added to the timeline; non-state events keep the original empty array.
    private val applyWidgetSendEventState = Rule(
        name = "apply state events received as widget send_event",
        find = "injectRoomEvents(this.room,void 0,[],[t])",
        replace = "injectRoomEvents(this.room,void 0,t.isState()?[t]:[],[t])",
        marker = "slididng sync cannot be used in widget mode",
    )

    private val rules = listOf(
        disableMediaEncryption,
        mediaKeySizeMainBundle,
        mediaKeySizeWorkerBundle,
        acceptEchoParticipantIdentities,
        acceptEchoDataSenders,
        applyWidgetSendEventState,
    )

    /**
     * Applies every known rule to [content] of the asset served for [path].
     * Returns [content] unchanged when no rule matches.
     */
    fun patch(path: String, content: String): String {
        var patched = content
        for (rule in rules) {
            patched = when {
                rule.find in patched -> {
                    Timber.d("Applied the '${rule.name}' asset patch to $path")
                    patched.replace(rule.find, rule.replace)
                }
                rule.marker in patched -> {
                    Timber.e("Could not apply the '${rule.name}' asset patch to $path, the embedded Element Call assets may have changed")
                    patched
                }
                else -> patched
            }
        }
        return patched
    }
}
