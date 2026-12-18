// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.platform

import android.content.Context
import android.content.Intent

/**
 * Share text (US-009, D-017, D-023 G-8): `<title>\n<url>\n\nvia FounderGuru – <app link>`. Stored URLs already have
 * the tracking parameters removed at ingest (`UrlNormaliser.clean`); no redirect is resolved. The app link is the website
 * (Play badge, APK, contact), tagged so visits from shares can be told apart.
 */
object Sharer {
    const val APP_LINK = "https://ukpratik.github.io/founderguru/?utm_source=share&utm_medium=app"

    fun text(title: String, url: String): String = "$title\n$url\n\nvia FounderGuru – $APP_LINK"

    fun share(context: Context, title: String, url: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text(title, url))
        context.startActivity(Intent.createChooser(send, null))
    }
}
