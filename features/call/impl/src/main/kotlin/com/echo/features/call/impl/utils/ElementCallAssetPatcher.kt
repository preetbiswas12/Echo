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
 * Echo LiveKit deployment and negotiate media E2EE with 32-byte keys.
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

    // Forces per-participant encryption even when the room has no encryption state event, keeping
    // the SHARED_KEY (password) branch of the original condition untouched.
    private val forcePerParticipantEncryption = Rule(
        name = "force per-participant encryption",
        find = "a.hasEncryptionStateEvent()?{kind:qk.PER_PARTICIPANT}:{kind:qk.NONE}",
        replace = "{kind:qk.PER_PARTICIPANT}",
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

    private val rules = listOf(
        forcePerParticipantEncryption,
        mediaKeySizeMainBundle,
        mediaKeySizeWorkerBundle,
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
