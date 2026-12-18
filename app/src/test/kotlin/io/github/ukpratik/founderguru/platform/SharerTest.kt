// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.platform

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SharerTest {
    @Test fun `share text is the headline, the link and the website`() {
        assertThat(Sharer.text("Acme raises \$5M", "https://example.com/a"))
            .isEqualTo("Acme raises \$5M\nhttps://example.com/a\n\nvia FounderGuru – https://ukpratik.github.io/founderguru/?utm_source=share&utm_medium=app")
    }
}
