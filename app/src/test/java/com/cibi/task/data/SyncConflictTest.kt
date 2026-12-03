package com.cibi.task.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncConflictTest {
    private val local = Note("note", "owner", title = "Today", body = "local", dailyDate = "2026-12-03", updatedAt = 20)

    @Test fun offlineDailyPageConflictIsPreserved() {
        val remote = local.remote().copy(body = "cloud", updatedAt = 10)
        assertTrue(needsRecovery(local, remote))
    }

    @Test fun ordinaryEditOnKnownBaseDoesNotConflict() {
        val remote = local.remote().copy(body = "old", updatedAt = 10)
        assertFalse(needsRecovery(local.copy(baseUpdatedAt = 10), remote))
    }

    @Test fun identicalPagesDoNotNeedRecovery() {
        val remote = local.remote().copy(updatedAt = 10)
        assertFalse(needsRecovery(local, remote))
    }
}
