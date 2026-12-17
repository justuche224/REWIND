package com.zynkart.rewind.disguise

/** Whether the current VaultActivity session may show Rewind. Unknown until the disguise state loads. */
enum class EntryGate { Unknown, Allowed, Denied }

/** Pure entry rules for VaultActivity while the disguise is on. */
object VaultEntryGuard {
    /** Disguised entry needs a fresh challenge-code token, or a grant earlier in this same session. */
    fun allow(disguised: Boolean, alreadyGranted: Boolean, tokenValid: Boolean): Boolean =
        !disguised || alreadyGranted || tokenValid

    /**
     * Leaving a disguised session ends it, so the launcher's task resume can't land back in Rewind.
     * Rotation and our own trips out to a system screen (folder picker, share sheet, ...) keep it.
     */
    /** Same window as the biometric auto-lock grace period. */
    const val EXEMPT_RETURN_WINDOW_MS = 120_000L

    /**
     * A disguised session kept alive for an external screen expires if the user comes back later than
     * [EXEMPT_RETURN_WINDOW_MS]; they must go through the challenge code again.
     */
    fun exemptReturnExpired(exemptStopAtMs: Long, nowMs: Long): Boolean =
        exemptStopAtMs > 0L && nowMs - exemptStopAtMs > EXEMPT_RETURN_WINDOW_MS

    fun finishOnStop(disguised: Boolean, changingConfig: Boolean, externalLaunchPending: Boolean): Boolean =
        disguised && !changingConfig && !externalLaunchPending
}
