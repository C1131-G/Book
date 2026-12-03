package com.cibi.task

import android.app.Application
import androidx.room.Room
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.cibi.task.data.BookRepository
import com.cibi.task.data.CnotDatabase
import com.cibi.task.data.GraphRepository
import com.cibi.task.data.MIGRATION_1_2
import com.cibi.task.data.MIGRATION_2_3
import com.cibi.task.data.NotesRepository
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

class CnotApplication : Application() {
    val client by lazy {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_KEY.isBlank()) {
            null
        } else {
            createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
                install(Auth)
                install(Postgrest)
                install(Storage)
            }
        }
    }
    val database by lazy {
        Room
            .databaseBuilder(
                this,
                CnotDatabase::class.java,
                "cnot.db",
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
    }
    val notes by lazy { NotesRepository(this, database, requireNotNull(client)) }
    val graph by lazy { GraphRepository(database, requireNotNull(client)) }
    val books by lazy { BookRepository(this, database, requireNotNull(client)) }

    fun scheduleSync() {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(this).enqueueUniqueWork(
            "cnot-sync",
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(constraints).build(),
        )
    }
}
