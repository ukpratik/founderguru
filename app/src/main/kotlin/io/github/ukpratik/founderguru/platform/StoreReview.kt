// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * The store's in-app rating dialog. Chosen at compile time by source set: `src/play` asks Google Play (the only code
 * that links the Play review library); `src/release` (F-Droid/GitHub) and `src/debug` have a no-op, so those APKs carry
 * no Google classes (`scripts/check-no-google.sh`). Built by `StoreReviews.create(context)` in each source set.
 */
interface StoreReview {
    /** True only in the Google Play build: enables the rating prompt and About › Rate on Google Play. */
    val available: Boolean

    /**
     * Prepares Google Play's rating dialog (`requestReview`, an IPC to the Play Store that takes a moment). Returns the
     * ticket for [show], or null if Play can't (no Play Store, offline). Never throws; failures are silent.
     */
    suspend fun request(activity: Activity): Any?

    /**
     * Launches the dialog prepared by [request] (`launchReview`). Returns true if the launch was made. Google never says
     * whether the dialog was shown or whether the user rated, and shows nothing to people who already rated or are over
     * its quota. Never throws; failures are silent.
     */
    suspend fun show(activity: Activity, ticket: Any): Boolean
}

/** About › Rate on Google Play (Play build only): the Play Store app, else the Play web page. */
object StoreListing {
    fun open(context: Context): Boolean {
        val id = context.packageName
        return listOf("market://details?id=$id", "https://play.google.com/store/apps/details?id=$id").any { url ->
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }
}
