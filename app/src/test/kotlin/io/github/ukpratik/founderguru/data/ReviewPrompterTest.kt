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

    private suspend fun ReviewPrompter.readAndReturn(): Boolean {
        var launched = false
        onStoryOpened()
        onResume { launched = true }
        return launched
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
        var launched = false
        nextSession.onResume { launched = true }
        assertThat(launched).isFalse()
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
}
