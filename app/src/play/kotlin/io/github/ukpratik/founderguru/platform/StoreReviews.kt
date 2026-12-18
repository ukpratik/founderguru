// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.platform

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewInfo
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

    // Silent on failure (no Play Store, quota, offline): the user is never told.
    override suspend fun request(activity: Activity): Any? = try {
        ReviewManagerFactory.create(context).requestReview()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    override suspend fun show(activity: Activity, ticket: Any): Boolean = try {
        ReviewManagerFactory.create(context).launchReview(activity, ticket as ReviewInfo)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
}
