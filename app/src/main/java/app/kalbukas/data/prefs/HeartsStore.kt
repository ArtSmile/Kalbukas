package app.kalbukas.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import app.kalbukas.di.SettingsPrefs
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.repository.HeartsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Hearts of the challenge mode, kept next to the settings (SPEC.md §4: `hearts`, `heartsUpdatedAt`). */
@Singleton
class HeartsStore
    @Inject
    constructor(
        @param:SettingsPrefs private val store: DataStore<Preferences>,
    ) : HeartsRepository {
        override fun observe(): Flow<HeartsState?> =
            store.data.map { prefs ->
                val hearts = prefs[HEARTS] ?: return@map null
                val at = prefs[UPDATED_AT] ?: return@map null
                HeartsState(hearts, Instant.ofEpochMilli(at))
            }

        override suspend fun load(): HeartsState? = observe().first()

        override suspend fun save(state: HeartsState) {
            store.edit {
                it[HEARTS] = state.hearts
                it[UPDATED_AT] = state.updatedAt.toEpochMilli()
            }
        }

        override suspend fun clear() {
            store.edit {
                it.remove(HEARTS)
                it.remove(UPDATED_AT)
            }
        }

        private companion object {
            val HEARTS = intPreferencesKey("hearts")
            val UPDATED_AT = longPreferencesKey("hearts_updated_at")
        }
    }
