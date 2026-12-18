// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.ukpratik.founderguru.core.review

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ReviewPromptPolicyTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private var now = Instant.parse("2026-12-18T06:00:00Z").toEpochMilli() // 11:30 on the 18th in Kolkata
    private val policy = ReviewPromptPolicy({ now }, { zone })
    private val today = LocalDate.of(2026, 12, 18).toEpochDay()
    private val ready = ReviewState(storiesOpenedCount = 4)

    @Test fun `not before the fourth opened story`() {
        assertThat(policy.shouldAsk(ReviewState(storiesOpenedCount = 0), false)).isFalse()
        assertThat(policy.shouldAsk(ReviewState(storiesOpenedCount = 3), false)).isFalse()
        assertThat(policy.shouldAsk(ReviewState(storiesOpenedCount = 4), false)).isTrue()
        assertThat(policy.shouldAsk(ReviewState(storiesOpenedCount = 40), false)).isTrue()
    }

    @Test fun `at most once per session`() {
        assertThat(policy.shouldAsk(ready, askedThisSession = true)).isFalse()
    }

    @Test fun `at most once per calendar day`() {
        assertThat(policy.shouldAsk(ready.copy(lastReviewAskEpochDay = today, reviewAskCount = 1), false)).isFalse()
        assertThat(policy.shouldAsk(ready.copy(lastReviewAskEpochDay = today - 1, reviewAskCount = 1), false)).isTrue()
    }

    @Test fun `the day is the local day, not the UTC day`() {
        now = Instant.parse("2026-12-18T20:00:00Z").toEpochMilli() // 01:30 on the 19th in Kolkata, still the 18th in UTC
        assertThat(policy.today()).isEqualTo(today + 1)
        assertThat(policy.shouldAsk(ready.copy(lastReviewAskEpochDay = today, reviewAskCount = 1), false)).isTrue()
    }

    @Test fun `a clock set back does not ask again`() {
        assertThat(policy.shouldAsk(ready.copy(lastReviewAskEpochDay = today + 3, reviewAskCount = 1), false)).isFalse()
    }

    @Test fun `stops after five asks`() {
        assertThat(policy.shouldAsk(ready.copy(lastReviewAskEpochDay = today - 1, reviewAskCount = 4), false)).isTrue()
        assertThat(policy.shouldAsk(ready.copy(lastReviewAskEpochDay = today - 1, reviewAskCount = 5), false)).isFalse()
    }

    @Test fun `never again after rating by hand`() {
        assertThat(policy.shouldAsk(ready.copy(rateTappedManually = true), false)).isFalse()
    }
}
