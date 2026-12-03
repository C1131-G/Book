package com.cibi.task.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE notes ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE notes SET createdAt = updatedAt WHERE createdAt = 0")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS books (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, title TEXT NOT NULL, author TEXT NOT NULL, description TEXT NOT NULL, ownership TEXT NOT NULL, status TEXT NOT NULL, rating INTEGER, review TEXT NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL, revision INTEGER NOT NULL, baseUpdatedAt INTEGER, dirty INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_books_ownerId ON books(ownerId)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS chapters (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, bookId TEXT NOT NULL, title TEXT NOT NULL, notes TEXT NOT NULL, position INTEGER NOT NULL, isRead INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL, revision INTEGER NOT NULL, baseUpdatedAt INTEGER, dirty INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chapters_ownerId ON chapters(ownerId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chapters_bookId ON chapters(bookId)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS reading_sessions (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, bookId TEXT NOT NULL, chapterId TEXT NOT NULL, readDate TEXT NOT NULL, notes TEXT NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL, revision INTEGER NOT NULL, baseUpdatedAt INTEGER, dirty INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_reading_sessions_ownerId ON reading_sessions(ownerId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_reading_sessions_bookId ON reading_sessions(bookId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_reading_sessions_chapterId ON reading_sessions(chapterId)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS book_covers (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, bookId TEXT NOT NULL, mimeType TEXT NOT NULL, path TEXT NOT NULL, updatedAt INTEGER NOT NULL, deleted INTEGER NOT NULL, revision INTEGER NOT NULL, baseUpdatedAt INTEGER, dirty INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_book_covers_ownerId ON book_covers(ownerId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_book_covers_bookId ON book_covers(bookId)")
        }
    }
