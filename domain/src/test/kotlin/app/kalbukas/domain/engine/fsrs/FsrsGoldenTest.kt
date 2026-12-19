package app.kalbukas.domain.engine.fsrs

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

/**
 * Reference sequences produced by py-fsrs 5.1.3 (FSRS-5, default weights, steps 1m/10m and 10m, fuzz off).
 * Each step: rating, minutes after the previous due date, review time, then the expected state, step (−1 = none),
 * stability, difficulty and due date.
 */
class FsrsGoldenTest {
    private val scheduler = FsrsScheduler(FsrsParameters(enableFuzz = false))

    private data class Step(
        val rating: Int,
        val offsetMinutes: Long,
        val at: String,
        val state: String,
        val step: Int,
        val stability: Double,
        val difficulty: Double,
        val due: String,
    )

    private val golden =
        mapOf(
            "goodPath" to
                listOf(
                    Step(3, 0, "2026-01-05T09:00:00Z", "LEARNING", 1, 3.173, 5.282434422319005, "2026-01-05T09:10:00Z"),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:10:00Z",
                        "REVIEW",
                        -1,
                        4.466858064362218,
                        5.272967931287446,
                        "2026-01-09T09:10:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-09T09:10:00Z",
                        "REVIEW",
                        -1,
                        14.217284109332127,
                        5.263544986114632,
                        "2026-01-23T09:10:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-23T09:10:00Z",
                        "REVIEW",
                        -1,
                        43.72509406220378,
                        5.254165386489613,
                        "2026-03-08T09:10:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-03-08T09:10:00Z",
                        "REVIEW",
                        -1,
                        124.79655604607703,
                        5.244828933022869,
                        "2026-07-11T09:10:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-07-11T09:10:00Z",
                        "REVIEW",
                        -1,
                        328.4734410094181,
                        5.2355354272420715,
                        "2027-06-04T09:10:00Z",
                    ),
                ),
            "easyFirst" to
                listOf(
                    Step(
                        4,
                        0,
                        "2026-01-05T09:00:00Z",
                        "REVIEW",
                        -1,
                        15.69105,
                        3.2245015893713678,
                        "2026-01-21T09:00:00Z",
                    ),
                    Step(
                        4,
                        0,
                        "2026-01-21T09:00:00Z",
                        "REVIEW",
                        -1,
                        150.28356111866552,
                        2.1301214599670124,
                        "2026-06-20T09:00:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-06-20T09:00:00Z",
                        "REVIEW",
                        -1,
                        518.8499462655279,
                        2.1351556085622723,
                        "2027-11-21T09:00:00Z",
                    ),
                    Step(
                        2,
                        0,
                        "2027-11-21T09:00:00Z",
                        "REVIEW",
                        -1,
                        773.3312996540152,
                        3.4104981537416696,
                        "2030-01-02T09:00:00Z",
                    ),
                ),
            "lapse" to
                listOf(
                    Step(3, 0, "2026-01-05T09:00:00Z", "LEARNING", 1, 3.173, 5.282434422319005, "2026-01-05T09:10:00Z"),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:10:00Z",
                        "REVIEW",
                        -1,
                        4.466858064362218,
                        5.272967931287446,
                        "2026-01-09T09:10:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-09T09:10:00Z",
                        "REVIEW",
                        -1,
                        14.217284109332127,
                        5.263544986114632,
                        "2026-01-23T09:10:00Z",
                    ),
                    Step(
                        1,
                        0,
                        "2026-01-23T09:10:00Z",
                        "RELEARNING",
                        0,
                        2.504170139105898,
                        6.784232087673549,
                        "2026-01-23T09:20:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-23T09:20:00Z",
                        "REVIEW",
                        -1,
                        3.5252986386385876,
                        6.767857327381359,
                        "2026-01-27T09:20:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-27T09:20:00Z",
                        "REVIEW",
                        -1,
                        10.760826101730665,
                        6.751557890986513,
                        "2026-02-07T09:20:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-02-07T09:20:00Z",
                        "REVIEW",
                        -1,
                        28.4443180529374,
                        6.735333431999083,
                        "2026-03-07T09:20:00Z",
                    ),
                ),
            "hardLearning" to
                listOf(
                    Step(
                        2,
                        0,
                        "2026-01-05T09:00:00Z",
                        "LEARNING",
                        0,
                        1.18385,
                        6.488305268471453,
                        "2026-01-05T09:05:30Z",
                    ),
                    Step(
                        2,
                        0,
                        "2026-01-05T09:05:30Z",
                        "LEARNING",
                        0,
                        0.9942462110608663,
                        7.040501547390819,
                        "2026-01-05T09:11:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:11:00Z",
                        "LEARNING",
                        1,
                        1.3996711962933535,
                        7.022947947583929,
                        "2026-01-05T09:21:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:21:00Z",
                        "REVIEW",
                        -1,
                        1.9704168202390417,
                        7.005475094336151,
                        "2026-01-07T09:21:00Z",
                    ),
                    Step(
                        2,
                        0,
                        "2026-01-07T09:21:00Z",
                        "REVIEW",
                        -1,
                        2.8278317774976136,
                        7.471758997662115,
                        "2026-01-10T09:21:00Z",
                    ),
                ),
            "againLoop" to
                listOf(
                    Step(1, 0, "2026-01-05T09:00:00Z", "LEARNING", 0, 0.40255, 7.1949, "2026-01-05T09:01:00Z"),
                    Step(
                        1,
                        0,
                        "2026-01-05T09:01:00Z",
                        "LEARNING",
                        0,
                        0.20168903241409677,
                        8.082797017759107,
                        "2026-01-05T09:02:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:02:00Z",
                        "LEARNING",
                        1,
                        0.28393201416083236,
                        8.060448858788522,
                        "2026-01-05T09:12:00Z",
                    ),
                    Step(
                        1,
                        0,
                        "2026-01-05T09:12:00Z",
                        "LEARNING",
                        0,
                        0.14225803802629214,
                        8.664757032990705,
                        "2026-01-05T09:13:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:13:00Z",
                        "LEARNING",
                        1,
                        0.2002667709984526,
                        8.639731857950055,
                        "2026-01-05T09:23:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:23:00Z",
                        "REVIEW",
                        -1,
                        0.2819297954800566,
                        8.614821798714592,
                        "2026-01-06T09:23:00Z",
                    ),
                ),
            "late" to
                listOf(
                    Step(3, 0, "2026-01-05T09:00:00Z", "LEARNING", 1, 3.173, 5.282434422319005, "2026-01-05T09:10:00Z"),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:10:00Z",
                        "REVIEW",
                        -1,
                        4.466858064362218,
                        5.272967931287446,
                        "2026-01-09T09:10:00Z",
                    ),
                    Step(
                        3,
                        14400,
                        "2026-01-19T09:10:00Z",
                        "REVIEW",
                        -1,
                        32.40427975178922,
                        5.263544986114632,
                        "2026-02-20T09:10:00Z",
                    ),
                    Step(
                        3,
                        57600,
                        "2026-04-01T09:10:00Z",
                        "REVIEW",
                        -1,
                        154.9421910315063,
                        5.254165386489613,
                        "2026-09-03T09:10:00Z",
                    ),
                    Step(
                        1,
                        4320,
                        "2026-09-06T09:10:00Z",
                        "RELEARNING",
                        0,
                        7.040542322300678,
                        6.777925624571879,
                        "2026-09-06T09:20:00Z",
                    ),
                    Step(
                        4,
                        0,
                        "2026-09-06T09:20:00Z",
                        "REVIEW",
                        -1,
                        16.613954198650777,
                        6.241149647592957,
                        "2026-09-23T09:20:00Z",
                    ),
                ),
            "early" to
                listOf(
                    Step(3, 0, "2026-01-05T09:00:00Z", "LEARNING", 1, 3.173, 5.282434422319005, "2026-01-05T09:10:00Z"),
                    Step(
                        3,
                        0,
                        "2026-01-05T09:10:00Z",
                        "REVIEW",
                        -1,
                        4.466858064362218,
                        5.272967931287446,
                        "2026-01-09T09:10:00Z",
                    ),
                    Step(
                        3,
                        -2880,
                        "2026-01-07T09:10:00Z",
                        "REVIEW",
                        -1,
                        9.577432422219635,
                        5.263544986114632,
                        "2026-01-17T09:10:00Z",
                    ),
                    Step(
                        3,
                        -720,
                        "2026-01-16T21:10:00Z",
                        "REVIEW",
                        -1,
                        29.552133173026355,
                        5.254165386489613,
                        "2026-02-15T21:10:00Z",
                    ),
                    Step(
                        3,
                        0,
                        "2026-02-15T21:10:00Z",
                        "REVIEW",
                        -1,
                        87.41904017253864,
                        5.244828933022869,
                        "2026-05-13T21:10:00Z",
                    ),
                ),
        )

    @Test
    fun `sequences match py-fsrs`() {
        golden.forEach { (name, steps) ->
            var card = FsrsCard(id = "golden", due = Instant.parse(steps.first().at))
            steps.forEachIndexed { i, expected ->
                val now = if (i == 0) card.due else card.due.plus(Duration.ofMinutes(expected.offsetMinutes))
                assertWithMessage("$name #$i time").that(now).isEqualTo(Instant.parse(expected.at))
                card = scheduler.review(card, Rating.of(expected.rating), now).first
                val where = "$name #$i"
                assertWithMessage("$where state").that(card.state.name).isEqualTo(expected.state)
                if (expected.step >= 0) assertWithMessage("$where step").that(card.step).isEqualTo(expected.step)
                assertWithMessage("$where S").that(card.stability!!).isWithin(TOLERANCE).of(expected.stability)
                assertWithMessage("$where D").that(card.difficulty!!).isWithin(TOLERANCE).of(expected.difficulty)
                assertWithMessage("$where due").that(card.due).isEqualTo(Instant.parse(expected.due))
            }
        }
    }

    @Test
    fun `retrievability matches py-fsrs`() {
        val t0 = Instant.parse("2026-01-05T09:00:00Z")
        var card = scheduler.review(FsrsCard(id = "r", due = t0), Rating.GOOD, t0).first
        card = scheduler.review(card, Rating.GOOD, card.due).first
        val last = card.lastReview!!
        mapOf(
            0L to 1.0,
            1L to 0.9747343603611249,
            3L to 0.9294632247926027,
            10L to 0.8097419458759996,
            30L to 0.62312994191238,
        ).forEach { (days, expected) ->
            assertWithMessage("day $days")
                .that(scheduler.retrievability(card, last.plus(Duration.ofDays(days))))
                .isWithin(TOLERANCE)
                .of(expected)
        }
        // a card is 90% likely to be remembered after S days
        val sDays = Duration.ofDays(card.stability!!.toLong())
        assertThat(scheduler.retrievability(card, last.plus(sDays))).isAtLeast(0.9)
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
