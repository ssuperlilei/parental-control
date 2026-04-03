package com.parentalcontrol.di

import android.content.Context
import androidx.room.Room
import com.parentalcontrol.data.db.AppDatabase
import com.parentalcontrol.data.db.dao.PendingBrowseHistoryDao
import com.parentalcontrol.data.db.dao.PendingEventDao
import com.parentalcontrol.data.db.dao.PendingLocationDao
import com.parentalcontrol.data.db.dao.PendingScreenshotDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    @Singleton
    fun providePendingEventDao(db: AppDatabase): PendingEventDao =
        db.pendingEventDao()

    @Provides
    @Singleton
    fun providePendingBrowseHistoryDao(db: AppDatabase): PendingBrowseHistoryDao =
        db.pendingBrowseHistoryDao()

    @Provides
    @Singleton
    fun providePendingLocationDao(db: AppDatabase): PendingLocationDao =
        db.pendingLocationDao()

    @Provides
    @Singleton
    fun providePendingScreenshotDao(db: AppDatabase): PendingScreenshotDao =
        db.pendingScreenshotDao()
}
