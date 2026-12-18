// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.platform

import android.app.Activity
import android.content.Context

/** Release build: no store review and no Google code (the F-Droid/GitHub APK must stay Google-free). */
object StoreReviews {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context): StoreReview = NoStoreReview
}

private object NoStoreReview : StoreReview {
    override val available = false
    override suspend fun request(activity: Activity): Any? = null
    override suspend fun show(activity: Activity, ticket: Any) = false
}
