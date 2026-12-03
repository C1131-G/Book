package com.cibi.task

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as CnotApplication
        val client = app.client ?: return Result.failure()
        val status = withTimeoutOrNull(15000) { client.auth.sessionStatus.first { it !is SessionStatus.Initializing } }
        val owner = (status as? SessionStatus.Authenticated)?.session?.user?.id ?: return Result.retry()
        return try {
            app.notes.sync(owner)
            app.books.sync(owner)
            app.graph.sync(owner)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
