package com.cibi.task.data

import java.time.LocalDate
import java.util.UUID

internal fun validateBackup(
    data: BackupManifest,
    entries: Set<String>,
) {
    require(data.version == 1) { "This backup version is not supported." }
    val ids =
        data.notes.map { it.id } + data.topics.map { it.id } + data.books.map { it.id } +
            data.chapters.map { it.id } + data.sessions.map { it.id } + data.photos.map { it.id } + data.covers.map { it.id }
    require(ids.size == ids.toSet().size) { "Backup contains duplicate IDs." }
    ids.forEach { require(UUID.fromString(it).toString() == it.lowercase()) { "Invalid record ID." } }
    val notes = data.notes.associateBy { it.id }
    val books = data.books.associateBy { it.id }
    val chapters = data.chapters.associateBy { it.id }
    require(data.notes.mapNotNull { it.dailyDate }.let { it.size == it.toSet().size }) { "Duplicate daily pages." }
    data.notes.forEach { it.dailyDate?.let(LocalDate::parse) }
    data.topics.forEach { require(it.title.isNotBlank()) }
    data.books.forEach {
        require(it.title.isNotBlank() && it.ownership in setOf("owned", "want_to_buy", "other"))
        require(it.status in setOf("unread", "reading", "finished", "paused") && (it.rating == null || it.rating in 1..5))
    }
    data.chapters.forEach { require(it.title.isNotBlank() && it.bookId in books) }
    data.sessions.forEach {
        require(chapters[it.chapterId]?.bookId == it.bookId)
        LocalDate.parse(it.readDate)
    }
    val mimeTypes = setOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif", "image/gif")
    data.photos.forEach { require(it.noteId in notes && it.mimeType in mimeTypes && "photos/${it.id}" in entries) }
    data.covers.forEach { require(it.bookId in books && it.mimeType in mimeTypes && "covers/${it.id}" in entries) }
    val nodes = data.notes.map { "note:${it.id}" } + data.topics.map { "topic:${it.id}" } + data.books.map { "book:${it.id}" }
    data.connections.forEach {
        val from = "${it.fromType}:${it.fromId}"
        val to = "${it.toType}:${it.toId}"
        require(from in nodes && to in nodes && from != to) { "Backup contains a broken connection." }
    }
}

internal suspend fun importBackup(
    db: CnotDatabase,
    owner: String,
    data: BackupManifest,
    ids: Map<String, String>,
) {
    fun id(old: String) = requireNotNull(ids[old])
    val notes = db.notes()
    val graph = db.graph()
    val books = db.books()
    for (note in data.notes) {
        val date = note.dailyDate?.takeIf { notes.daily(owner, it) == null }
        notes.save(note.local().copy(id = id(note.id), ownerId = owner, dailyDate = date, revision = 1, baseUpdatedAt = null, dirty = true))
    }
    for (photo in data.photos) {
        val noteId = id(photo.noteId)
        val photoId = id(photo.id)
        notes.savePhoto(photo.local().copy(id = photoId, ownerId = owner, noteId = noteId, path = "$owner/$noteId/$photoId", dirty = true))
    }
    for (topic in data.topics) {
        graph.saveTopic(
            topic.local().copy(id = id(topic.id), ownerId = owner, revision = 1, baseUpdatedAt = null, dirty = true),
        )
    }
    for (book in data.books) books.saveBook(book.copy(id = id(book.id), ownerId = owner, revision = 1, baseUpdatedAt = null, dirty = true))
    for (chapter in data.chapters) {
        books.saveChapter(
            chapter.copy(
                id = id(chapter.id),
                ownerId = owner,
                bookId = id(chapter.bookId),
                revision = 1,
                baseUpdatedAt = null,
                dirty = true,
            ),
        )
    }
    for (session in data.sessions) {
        books.saveSession(
            session.copy(
                id = id(session.id),
                ownerId = owner,
                bookId = id(session.bookId),
                chapterId = id(session.chapterId),
                revision = 1,
                baseUpdatedAt = null,
                dirty = true,
            ),
        )
    }
    for (cover in data.covers) {
        val bookId = id(cover.bookId)
        val coverId = id(cover.id)
        books.saveCover(
            cover.copy(
                id = coverId,
                ownerId = owner,
                bookId = bookId,
                path = "$owner/books/$bookId/$coverId",
                revision = 1,
                baseUpdatedAt = null,
                dirty = true,
            ),
        )
    }
    for (edge in data.connections) {
        val first = GraphNode(edge.fromType, id(edge.fromId), "")
        val second = GraphNode(edge.toType, id(edge.toId), "")
        val (a, b) = listOf(first, second).sortedBy { it.key }
        graph.saveConnection(Connection(connectionId(owner, a, b), owner, a.type, a.id, b.type, b.id, edge.updatedAt))
    }
}
