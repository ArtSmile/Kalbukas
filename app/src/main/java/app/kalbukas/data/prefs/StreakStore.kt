package app.kalbukas.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.kalbukas.di.StreakPrefs
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.repository.StreakRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** DataStore `streak` (SPEC.md §4, §5.5). */
@Singleton
class StreakStore
    @Inject
    constructor(
        @param:StreakPrefs private val store: DataStore<Preferences>,
    ) : StreakRepository {
        override val streak: Flow<StreakState> = store.data.map { it.toState() }

        override suspend fun update(transform: (StreakState) -> StreakState) {
            store.edit { prefs ->
                val next = transform(prefs.toState())
                prefs[CURRENT] = next.current
                prefs[LONGEST] = next.longest
                val last = next.lastActiveDate
                if (last == null) prefs.remove(LAST_ACTIVE) else prefs[LAST_ACTIVE] = last
            }
        }

        private fun Preferences.toState() =
            StreakState(
                current = this[CURRENT] ?: 0,
                longest = this[LONGEST] ?: 0,
                lastActiveDate = this[LAST_ACTIVE],
            )

        private companion object {
            val CURRENT = intPreferencesKey("current_streak")
            val LONGEST = intPreferencesKey("longest_streak")
            val LAST_ACTIVE = stringPreferencesKey("last_active_date")
        }
    }
