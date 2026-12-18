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
 * [ReviewPromptPolicy] and, if it agrees, records the ask and launches the store dialog. Never while reading, never from
 * a button, no question first. One instance per process, so "this session" is the process.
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

    /** A story opened in the browser or a Custom Tab. */
    fun onStoryOpened() {
        if (!available) return
        returnPending = true
        countWrite = scope.launch { settings.incrementStoriesOpened() }
    }

    /**
     * The app is in front again. If this is the return from a story and the policy allows it, records the ask, then
     * calls [launch] (which shows the store dialog only while the activity is still resumed, and never throws).
     */
    suspend fun onResume(launch: suspend () -> Unit) {
        if (!available || !returnPending) return
        returnPending = false
        countWrite?.join()
        if (!policy.shouldAsk(settings.current().review, askedThisSession)) return
        askedThisSession = true
        settings.recordReviewAsk(policy.today())
        launch()
    }

    /** About › Rate on Google Play was tapped: never prompt again. */
    fun onRateTapped() {
        scope.launch { settings.setRateTappedManually() }
    }
}
