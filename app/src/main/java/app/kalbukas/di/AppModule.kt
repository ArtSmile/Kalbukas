package app.kalbukas.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.kalbukas.BuildConfig
import app.kalbukas.data.content.AndroidAssetSource
import app.kalbukas.data.content.AssetSource
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.dao.ContentDao
import app.kalbukas.data.db.dao.FsrsDao
import app.kalbukas.data.db.dao.GamificationDao
import app.kalbukas.data.db.dao.LeagueDao
import app.kalbukas.data.db.dao.LessonProgressDao
import app.kalbukas.data.db.dao.MistakeDao
import app.kalbukas.data.db.dao.WalletDao
import app.kalbukas.data.db.dao.XpDao
import app.kalbukas.data.db.migrations.ALL_MIGRATIONS
import app.kalbukas.data.prefs.HeartsStore
import app.kalbukas.data.prefs.SettingsStore
import app.kalbukas.data.prefs.StreakStore
import app.kalbukas.data.repository.CaseLabRepositoryImpl
import app.kalbukas.data.repository.CurriculumRepositoryImpl
import app.kalbukas.data.repository.DuelRepositoryImpl
import app.kalbukas.data.repository.GamificationRepositoryImpl
import app.kalbukas.data.repository.LeagueRepositoryImpl
import app.kalbukas.data.repository.LessonRepositoryImpl
import app.kalbukas.data.repository.MistakeRepositoryImpl
import app.kalbukas.data.repository.ProgressRepositoryImpl
import app.kalbukas.data.repository.ReviewRepositoryImpl
import app.kalbukas.data.repository.ShopRepositoryImpl
import app.kalbukas.data.repository.StoryRepositoryImpl
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.repository.CaseLabRepository
import app.kalbukas.domain.repository.ContentSync
import app.kalbukas.domain.repository.CurriculumRepository
import app.kalbukas.domain.repository.DuelRepository
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.LeagueRepository
import app.kalbukas.domain.repository.LessonRepository
import app.kalbukas.domain.repository.MistakeRepository
import app.kalbukas.domain.repository.ProgressRepository
import app.kalbukas.domain.repository.ReviewRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.ShopRepository
import app.kalbukas.domain.repository.StoryRepository
import app.kalbukas.domain.repository.StreakRepository
import app.kalbukas.domain.update.AppUpdateManager
import app.kalbukas.platform.audio.CascadingSpeechOutput
import app.kalbukas.platform.audio.SoundEffects
import app.kalbukas.platform.audio.SoundPoolSoundEffects
import app.kalbukas.platform.audio.SpeechOutput
import app.kalbukas.platform.update.AppUpdateManagerImpl
import app.kalbukas.platform.update.GitHubReleaseClient
import app.kalbukas.platform.update.HttpUrlConnectionUpdateClient
import app.kalbukas.platform.update.UpdateHttpClient
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemDefaultZone()

    @Provides
    @Singleton
    fun eventBus(): DomainEventBus = DomainEventBus()

    @Provides
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun assetSource(
        @ApplicationContext context: Context,
    ): AssetSource = AndroidAssetSource(context.assets)

    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): KalbukasDatabase =
        Room
            .databaseBuilder(context, KalbukasDatabase::class.java, KalbukasDatabase.NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .build()

    @Provides fun contentDao(db: KalbukasDatabase): ContentDao = db.contentDao()

    @Provides fun lessonProgressDao(db: KalbukasDatabase): LessonProgressDao = db.lessonProgressDao()

    @Provides fun fsrsDao(db: KalbukasDatabase): FsrsDao = db.fsrsDao()

    @Provides fun mistakeDao(db: KalbukasDatabase): MistakeDao = db.mistakeDao()

    @Provides fun xpDao(db: KalbukasDatabase): XpDao = db.xpDao()

    @Provides fun walletDao(db: KalbukasDatabase): WalletDao = db.walletDao()

    @Provides fun leagueDao(db: KalbukasDatabase): LeagueDao = db.leagueDao()

    @Provides fun gamificationDao(db: KalbukasDatabase): GamificationDao = db.gamificationDao()

    @Provides
    @Singleton
    @SettingsPrefs
    fun settingsPrefs(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides
    @Singleton
    @StreakPrefs
    fun streakPrefs(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("streak") }

    @Provides
    @Singleton
    fun updateHttpClient(
        @IoDispatcher io: CoroutineDispatcher,
    ): UpdateHttpClient =
        HttpUrlConnectionUpdateClient(
            userAgent = "Kalbukas/${BuildConfig.VERSION_NAME}",
            io = io,
        )

    @Provides
    @Singleton
    fun gitHubReleaseClient(httpClient: UpdateHttpClient): GitHubReleaseClient =
        GitHubReleaseClient(
            repo = BuildConfig.UPDATE_REPO,
            httpClient = httpClient,
        )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds
    @Singleton
    abstract fun contentSync(impl: ContentImporter): ContentSync

    @Binds
    @Singleton
    abstract fun curriculum(impl: CurriculumRepositoryImpl): CurriculumRepository

    @Binds
    @Singleton
    abstract fun progress(impl: ProgressRepositoryImpl): ProgressRepository

    @Binds
    @Singleton
    abstract fun lessons(impl: LessonRepositoryImpl): LessonRepository

    @Binds
    @Singleton
    abstract fun mistakes(impl: MistakeRepositoryImpl): MistakeRepository

    @Binds
    @Singleton
    abstract fun review(impl: ReviewRepositoryImpl): ReviewRepository

    @Binds
    @Singleton
    abstract fun stories(impl: StoryRepositoryImpl): StoryRepository

    @Binds
    @Singleton
    abstract fun caseLab(impl: CaseLabRepositoryImpl): CaseLabRepository

    @Binds
    @Singleton
    abstract fun league(impl: LeagueRepositoryImpl): LeagueRepository

    @Binds
    @Singleton
    abstract fun duel(impl: DuelRepositoryImpl): DuelRepository

    @Binds
    @Singleton
    abstract fun gamification(impl: GamificationRepositoryImpl): GamificationRepository

    @Binds
    @Singleton
    abstract fun shop(impl: ShopRepositoryImpl): ShopRepository

    @Binds
    @Singleton
    abstract fun hearts(impl: HeartsStore): HeartsRepository

    @Binds
    @Singleton
    abstract fun speechOutput(impl: CascadingSpeechOutput): SpeechOutput

    @Binds
    @Singleton
    abstract fun soundEffects(impl: SoundPoolSoundEffects): SoundEffects

    @Binds
    @Singleton
    abstract fun settings(impl: SettingsStore): SettingsRepository

    @Binds
    @Singleton
    abstract fun streak(impl: StreakStore): StreakRepository

    @Binds
    @Singleton
    abstract fun appUpdateManager(impl: AppUpdateManagerImpl): AppUpdateManager
}
