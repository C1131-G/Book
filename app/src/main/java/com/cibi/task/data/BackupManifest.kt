package com.cibi.task.data

import kotlinx.serialization.Serializable

@Serializable
data class BackupManifest(
    val version: Int = 1,
    val notes: List<RemoteNote>,
    val photos: List<RemotePhoto>,
    val topics: List<RemoteTopic>,
    val connections: List<RemoteConnection>,
    val books: List<Book>,
    val chapters: List<Chapter>,
    val sessions: List<ReadingSession>,
    val covers: List<BookCover>,
)
