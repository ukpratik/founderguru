// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import io.github.ukpratik.founderguru.core.review.ReviewPromptPolicy
import io.github.ukpratik.founderguru.data.prefs.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneOffset

/** The rating prompt's trigger: only on the return from a story, from the 4th story, once per session and day. */
class ReviewPrompterTest {
    private val dir: File = Files.createTempDirectory("fg-review-test").toFile()
    private var now = Instant.parse("2026-12-18T10:00:00Z").toEpochMilli()
    private val policy = ReviewPromptPolicy({ now }, { ZoneOffset.UTC })

    private fun TestScope.store(scope: CoroutineScope = backgroundScope) =
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "settings.preferences_pb") })

    private var requests = 0
    private var shows = 0

    /** Fake Play flow. [inForeground] is the activity check; [whilePreparing] runs while Play prepares the dialog. */
    private suspend fun ReviewPrompter.returnNow(
        inForeground: () -> Boolean = { true },
        ticket: Any? = "ticket",
        launches: Boolean = true,
        whilePreparing: () -> Unit = {},
    ): Boolean = onResume(
        inForeground = inForeground,
        request = { requests++; whilePreparing(); ticket },
        show = { t -> assertThat(t).isEqualTo(ticket); shows++; launches },
    )

    private suspend fun ReviewPrompter.readAndReturn(): Boolean {
        onStoryOpened()
        return returnNow()
    }

    /** Opens the 4 stories the policy needs, the last return being made by [lastReturn]. */
    private suspend fun ReviewPrompter.fourthReturn(lastReturn: suspend ReviewPrompter.() -> Boolean): Boolean {
        repeat(3) { assertThat(readAndReturn()).isFalse() }
        onStoryOpened()
        return lastReturn()
    }

    @Test fun `asks on the return from the 4th story, then not again this session`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = true)
        repeat(3) { assertThat(prompter.readAndReturn()).isFalse() }
        assertThat(prompter.readAndReturn()).isTrue()
        now += 86_400_000L // the next day, same session
        assertThat(prompter.readAndReturn()).isFalse()
        val review = settings.current().review
        assertThat(review.storiesOpenedCount).isEqualTo(5)
        assertThat(review.reviewAskCount).isEqualTo(1)
        assertThat(review.lastReviewAskEpochDay).isEqualTo(policy.today() - 1)
    }

    @Test fun `a resume without a story open never asks`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = true)
        repeat(4) { prompter.readAndReturn() } // asked once
        val nextSession = ReviewPrompter(settings, policy, this, available = true)
        now += 86_400_000L
        assertThat(nextSession.returnNow()).isFalse()
        assertThat(nextSession.readAndReturn()).isTrue()
    }

    @Test fun `once a day across sessions`() = runTest {
        val settings = store()
        repeat(4) { ReviewPrompter(settings, policy, this, available = true).readAndReturn() }
        assertThat(ReviewPrompter(settings, policy, this, available = true).readAndReturn()).isFalse()
    }

    @Test fun `never after Rate on Google Play`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = true)
        prompter.onRateTapped()
        repeat(6) { assertThat(prompter.readAndReturn()).isFalse() }
        assertThat(settings.current().review.rateTappedManually).isTrue()
    }

    @Test fun `builds without a store count and store nothing`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = false)
        repeat(6) { assertThat(prompter.readAndReturn()).isFalse() }
        assertThat(settings.current().review.storiesOpenedCount).isEqualTo(0)
    }

    // BUG-014: the foreground check runs before Play prepares the dialog and again before it is shown, and a skipped
    // attempt uses up neither the day nor one of the 5 asks.

    @Test fun `not in the foreground on return - no request, no ask used, the next return asks`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = true)
        assertThat(prompter.fourthReturn { returnNow(inForeground = { false }) }).isFalse()
        assertThat(requests).isEqualTo(0)
        assertThat(settings.current().review.reviewAskCount).isEqualTo(0)
        assertThat(settings.current().review.lastReviewAskEpochDay).isNull()
        assertThat(prompter.readAndReturn()).isTrue() // same session, same day
        assertThat(settings.current().review.reviewAskCount).isEqualTo(1)
    }

    @Test fun `left the app while Play prepared the dialog - no dialog, no ask used`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = true)
        var resumed = true
        val launched = prompter.fourthReturn { returnNow(inForeground = { resumed }, whilePreparing = { resumed = false }) }
        assertThat(launched).isFalse()
        assertThat(requests).isEqualTo(1)
        assertThat(shows).isEqualTo(0)
        assertThat(settings.current().review.reviewAskCount).isEqualTo(0)
        assertThat(settings.current().review.lastReviewAskEpochDay).isNull()
        assertThat(prompter.readAndReturn()).isTrue() // back again later the same day: asks now
        assertThat(shows).isEqualTo(1)
    }

    @Test fun `opened another story while Play prepared the dialog - no dialog over it, no ask used`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = true)
        // The Custom Tab is launched before the activity pauses, so it is still RESUMED here: only the open is seen.
        val launched = prompter.fourthReturn { returnNow(whilePreparing = { prompter.onStoryOpened() }) }
        assertThat(launched).isFalse()
        assertThat(shows).isEqualTo(0)
        assertThat(settings.current().review.reviewAskCount).isEqualTo(0)
        assertThat(prompter.returnNow()).isTrue() // the return from that story asks
        assertThat(shows).isEqualTo(1)
    }

    @Test fun `Play failing to prepare or launch uses no ask`() = runTest {
        val settings = store()
        val prompter = ReviewPrompter(settings, policy, this, available = true)
        assertThat(prompter.fourthReturn { returnNow(ticket = null) }).isFalse()
        assertThat(shows).isEqualTo(0)
        prompter.onStoryOpened()
        assertThat(prompter.returnNow(launches = false)).isFalse()
        assertThat(shows).isEqualTo(1)
        assertThat(settings.current().review.reviewAskCount).isEqualTo(0)
        assertThat(prompter.readAndReturn()).isTrue()
        assertThat(settings.current().review.reviewAskCount).isEqualTo(1)
    }
}
