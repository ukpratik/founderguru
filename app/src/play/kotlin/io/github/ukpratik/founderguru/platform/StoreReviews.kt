// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.platform

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import kotlinx.coroutines.CancellationException

/** Google Play build: Google's In-App Review API (play-review-ktx, `playImplementation` only). */
object StoreReviews {
    fun create(context: Context): StoreReview = PlayStoreReview(context.applicationContext)
}

private class PlayStoreReview(private val context: Context) : StoreReview {
    override val available = true

    override suspend fun launch(activity: Activity) {
        try {
            val manager = ReviewManagerFactory.create(context)
            manager.launchReview(activity, manager.requestReview())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Silent on failure (no Play Store, quota, offline): the user is never told.
        }
    }
}
