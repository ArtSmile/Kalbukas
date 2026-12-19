package app.kalbukas

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.kalbukas.data.db.KalbukasDatabase

fun inMemoryDatabase(): KalbukasDatabase =
    Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), KalbukasDatabase::class.java)
        .allowMainThreadQueries()
        .build()
