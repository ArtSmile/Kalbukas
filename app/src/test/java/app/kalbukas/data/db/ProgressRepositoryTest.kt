package app.kalbukas.data.db

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.repository.ProgressRepositoryImpl
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.inMemoryDatabase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ProgressRepositoryTest {
    private val db = inMemoryDatabase()
    private val repository = ProgressRepositoryImpl(db, java.time.Clock.systemUTC(), DomainEventBus())

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `progress updates are emitted as a map keyed by lesson id`() =
        runTest {
            repository.observeLessonProgress().test {
                assertThat(awaitItem()).isEmpty()

                db.lessonProgressDao().upsert(LessonProgressEntity("u01.l01", "COMPLETED", 0.8f, 1, 1L))
                assertThat(awaitItem()).containsExactly("u01.l01", LessonProgress("u01.l01", 1, 0.8f))

                db.lessonProgressDao().upsert(LessonProgressEntity("u01.l01", "COMPLETED", 1f, 2, 2L))
                assertThat(awaitItem()["u01.l01"]).isEqualTo(LessonProgress("u01.l01", 2, 1f))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `wallet balance is the sum of transactions`() =
        runTest {
            val wallet = db.walletDao()
            wallet.insertTx(
                app.kalbukas.data.db.entity
                    .WalletTxEntity(delta = 50, reason = "LESSON", refId = null, at = 1),
            )
            wallet.insertTx(
                app.kalbukas.data.db.entity
                    .WalletTxEntity(delta = -20, reason = "SHOP", refId = null, at = 2),
            )

            wallet.observeBalance().test {
                assertThat(awaitItem()).isEqualTo(30)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
