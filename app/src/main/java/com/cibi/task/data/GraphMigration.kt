package com.cibi.task.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS topics (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, groupName TEXT NOT NULL, updatedAt INTEGER NOT NULL, revision INTEGER NOT NULL, baseUpdatedAt INTEGER, dirty INTEGER NOT NULL, deleted INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_topics_ownerId ON topics(ownerId)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS connections (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, fromType TEXT NOT NULL, fromId TEXT NOT NULL, toType TEXT NOT NULL, toId TEXT NOT NULL, updatedAt INTEGER NOT NULL, revision INTEGER NOT NULL, baseUpdatedAt INTEGER, dirty INTEGER NOT NULL, deleted INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_connections_ownerId ON connections(ownerId)")
        }
    }
