// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.ui.settings

import android.app.Application
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import io.github.ukpratik.founderguru.ui.theme.FounderGuruTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Google Play News and Magazines policy: About shows the publisher's contact details, the same as the website. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AboutContactTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `contact section shows publisher, email and website, and each row acts`() {
        val opened = mutableListOf<String>()
        val emailed = mutableListOf<String>()
        rule.setContent {
            FounderGuruTheme(dark = false) {
                AboutScreen(
                    version = "1.0.2", sourceCount = 24, hosts = listOf("example.com"), donateUrl = null,
                    onBack = {}, onOpen = { opened += it }, onEmail = { emailed += it }, onSources = {}, onCopyDiagnostics = {},
                )
            }
        }
        rule.onNodeWithContentDescription("Contact").assertExists()
        // The publisher row is not clickable, so its texts are separate nodes.
        rule.onNodeWithTag("contact-publisher").assertExists()
        rule.onNodeWithText("Publisher").assertExists()
        rule.onNodeWithText("UK Group").assertExists()
        rule.onNodeWithTag("contact-email").assertTextContains("Email").assertTextContains("pratikuk99@gmail.com").performClick()
        rule.onNodeWithTag("contact-website").assertTextContains("Website").assertTextContains("https://ukpratik.github.io/founderguru/").performClick()
        rule.onNodeWithTag("contact-page").assertTextContains("Contact page").assertTextContains("https://ukpratik.github.io/founderguru/contact/").performClick()
        assertThat(emailed).containsExactly("pratikuk99@gmail.com")
        assertThat(opened).containsExactly("https://ukpratik.github.io/founderguru/", "https://ukpratik.github.io/founderguru/contact/").inOrder()
    }

    @Test fun `links point at the published website and its contact page`() {
        assertThat(AboutLinks.EMAIL).isEqualTo("pratikuk99@gmail.com")
        assertThat(AboutLinks.WEBSITE).isEqualTo("https://ukpratik.github.io/founderguru/")
        assertThat(AboutLinks.CONTACT).isEqualTo("https://ukpratik.github.io/founderguru/contact/")
    }
}
