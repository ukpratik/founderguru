// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.data

import io.github.ukpratik.founderguru.core.review.ReviewPromptPolicy
import io.github.ukpratik.founderguru.data.prefs.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The in-app rating prompt (Google Play build only; [available] is false elsewhere and nothing is counted or stored).
 * Counts opened stories; when the user comes back from a story (the activity's ON_RESUME after an open), asks
 * [ReviewPromptPolicy] and, if it agrees, prepares and shows the store dialog. Never while reading, never from a button,
 * no question first. One instance per process, so "this session" is the process.
 *
 * BUG-014: Play prepares the dialog asynchronously, and meanwhile the user may open another story or leave the app. So
 * the foreground check (and "no story opened since this return") runs before the request and again after it, right
 * before the show, and the ask (day and count) is recorded only when the show is launched: a skipped attempt uses up
 * neither the day nor one of the asks, and a later return can try again.
 */
class ReviewPrompter(
    private val settings: SettingsStore,
    private val policy: ReviewPromptPolicy,
    private val scope: CoroutineScope,
    val available: Boolean,
) {
    private var returnPending = false
    private var askedThisSession = false
    private var countWrite: Job? = null
    /** Bumped on every story open, so an attempt can tell that a story was opened while it waited. */
    private var opens = 0L

    /** A story opened in the browser or a Custom Tab. */
    fun onStoryOpened() {
        if (!available) return
        opens++
        returnPending = true
        countWrite = scope.launch { settings.incrementStoriesOpened() }
    }

    /**
     * The app is in front again. If this is the return from a story and the policy allows it: [request] prepares the
     * store dialog and [show] launches it (both never throw), but only while [inForeground] holds (the activity is
     * resumed and not finishing) and no story was opened meanwhile, checked before [request] and again before [show].
     * Returns true if the dialog was launched; only then is the ask recorded.
     */
    suspend fun onResume(
        inForeground: () -> Boolean,
        request: suspend () -> Any?,
        show: suspend (Any) -> Boolean,
    ): Boolean {
        if (!available || !returnPending) return false
        returnPending = false
        val opensAtReturn = opens
        val stillHere = { inForeground() && opens == opensAtReturn }
        countWrite?.join()
        if (!policy.shouldAsk(settings.current().review, askedThisSession)) return false
        if (!stillHere()) return false
        val ticket = request() ?: return false
        // Play took a moment: the user may have opened another story or left the app. No dialog over either.
        if (!stillHere() || askedThisSession) return false
        askedThisSession = true
        if (!show(ticket)) {
            askedThisSession = false
            return false
        }
        settings.recordReviewAsk(policy.today())
        return true
    }

    /** About › Rate on Google Play was tapped: never prompt again. */
    fun onRateTapped() {
        scope.launch { settings.setRateTappedManually() }
    }
}
