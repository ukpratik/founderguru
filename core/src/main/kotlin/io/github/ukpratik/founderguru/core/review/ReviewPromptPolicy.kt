// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.core.review

import io.github.ukpratik.founderguru.core.time.Clock
import java.time.Instant
import java.time.ZoneId

/** What the app remembers about rating prompts (kept in the backed-up settings, so it survives a reinstall when restored). */
data class ReviewState(
    val storiesOpenedCount: Int = 0,
    /** Local calendar day (epoch day) of the last ask, or null if the app never asked. */
    val lastReviewAskEpochDay: Long? = null,
    val reviewAskCount: Int = 0,
    /** The user tapped About › Rate on Google Play: never ask again. */
    val rateTappedManually: Boolean = false,
)

/**
 * When to ask Google Play for its in-app rating dialog (Google Play build only). Google never says whether the dialog
 * showed or whether the user rated, and applies its own quota on top, so this only decides when the app *asks*:
 * - only after the user has opened [MILESTONE] stories,
 * - at most once per session and once per local calendar day,
 * - at most [MAX_ASKS] times per install, and never once the user rated by hand from About.
 */
class ReviewPromptPolicy(private val clock: Clock, private val zone: () -> ZoneId = ZoneId::systemDefault) {

    fun today(): Long = Instant.ofEpochMilli(clock.now()).atZone(zone()).toLocalDate().toEpochDay()

    fun shouldAsk(state: ReviewState, askedThisSession: Boolean): Boolean = when {
        askedThisSession -> false
        state.rateTappedManually -> false
        state.reviewAskCount >= MAX_ASKS -> false
        state.storiesOpenedCount < MILESTONE -> false
        else -> state.lastReviewAskEpochDay == null || today() > state.lastReviewAskEpochDay
    }

    companion object {
        const val MILESTONE = 4
        const val MAX_ASKS = 5
    }
}
