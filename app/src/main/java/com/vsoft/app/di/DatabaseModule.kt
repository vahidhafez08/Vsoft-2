package com.vsoft.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vsoft.app.data.db.AppDatabase
import com.vsoft.app.data.db.MIGRATION_1_2
import com.vsoft.app.data.db.MIGRATION_2_3
import com.vsoft.app.data.db.MIGRATION_3_4
import com.vsoft.app.data.db.MIGRATION_4_5
import com.vsoft.app.data.db.MIGRATION_5_6
import com.vsoft.app.data.db.MIGRATION_6_7
import com.vsoft.app.data.db.MIGRATION_7_8
import com.vsoft.app.data.db.MIGRATION_8_9
import com.vsoft.app.data.db.MIGRATION_9_10
import com.vsoft.app.data.db.MIGRATION_10_11
import com.vsoft.app.data.db.MIGRATION_11_12
import com.vsoft.app.data.db.seedDefaultInvestmentTypes
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun provideDb(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, "vsoft.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    seedDefaultInvestmentTypes(db)
                }
            })
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideDebtDao(db: AppDatabase) = db.debtDao()
    @Provides fun provideInvestmentDao(db: AppDatabase) = db.investmentDao()
    @Provides fun provideTransactionDao(db: AppDatabase) = db.transactionDao()
    @Provides fun provideAccountDao(db: AppDatabase) = db.accountDao()
    @Provides fun provideTransferDao(db: AppDatabase) = db.transferDao()
    @Provides fun provideDocumentDao(db: AppDatabase) = db.documentDao()
    @Provides fun provideProjectDao(db: AppDatabase) = db.projectDao()
    @Provides fun provideTaskDao(db: AppDatabase) = db.taskDao()
    @Provides fun provideSubtaskDao(db: AppDatabase) = db.subtaskDao()
    @Provides fun provideJobDao(db: AppDatabase) = db.jobDao()
    @Provides fun provideSmsInboxDao(db: AppDatabase) = db.smsInboxDao()
}
