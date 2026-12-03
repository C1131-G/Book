package com.cibi.task.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupRepository(
    private val context: Context,
    private val database: CnotDatabase,
) {
    private val json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    suspend fun export(
        owner: String,
        uri: Uri,
    ) = withContext(Dispatchers.IO) {
        val data =
            database.withTransaction {
                val dao = database.backup()
                BackupManifest(
                    notes = dao.notes(owner).map { it.remote() },
                    photos = dao.photos(owner).map { it.remote() },
                    topics = dao.topics(owner).map { it.remote() },
                    connections = dao.connections(owner).map { it.remote() },
                    books = dao.books(owner),
                    chapters = dao.chapters(owner),
                    sessions = dao.sessions(owner),
                    covers = dao.covers(owner),
                )
            }
        val files =
            data.photos.associate { "photos/${it.id}" to File(context.filesDir, "photos/$owner/${it.id}") } +
                data.covers.associate { "covers/${it.id}" to File(context.filesDir, "book-covers/$owner/${it.id}") }
        require(files.values.all { it.isFile }) { "Some images are still downloading. Sync and try again." }
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("Could not open the backup file.")
        output.use { raw ->
            ZipOutputStream(raw).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(json.encodeToString(data).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                files.forEach { (name, file) ->
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    suspend fun import(
        owner: String,
        uri: Uri,
    ): Int =
        withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "cnot-import-${UUID.randomUUID()}")
            check(directory.mkdirs())
            val created = mutableListOf<File>()
            try {
                val entries = mutableMapOf<String, File>()
                val input = context.contentResolver.openInputStream(uri) ?: error("Could not open the backup file.")
                input.use { raw ->
                    ZipInputStream(raw).use { zip ->
                        var total = 0L
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            val name = entry.name
                            require(
                                !entry.isDirectory && (name == "manifest.json" || name.matches(Regex("(photos|covers)/[0-9a-fA-F-]{36}"))),
                            ) {
                                "Invalid backup entry."
                            }
                            require(name !in entries) { "Duplicate backup entry." }
                            val file = File(directory, entries.size.toString())
                            file.outputStream().use { out ->
                                val buffer = ByteArray(8192)
                                var size = 0L
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    size += count
                                    total += count
                                    require(
                                        size <=
                                            if (name ==
                                                "manifest.json"
                                            ) {
                                                20_000_000
                                            } else {
                                                10_485_760
                                            },
                                    ) { "Backup entry is too large." }
                                    require(total <= 536_870_912) { "Backup is too large." }
                                    out.write(buffer, 0, count)
                                }
                            }
                            entries[name] = file
                            zip.closeEntry()
                        }
                    }
                }
                val manifest = entries["manifest.json"] ?: error("Backup manifest is missing.")
                val data = json.decodeFromString<BackupManifest>(manifest.readText())
                validateBackup(data, entries.keys)
                val ids =
                    (
                        data.notes.map { it.id } + data.topics.map { it.id } + data.books.map { it.id } +
                            data.chapters.map { it.id } + data.sessions.map { it.id } + data.photos.map { it.id } +
                            data.covers.map { it.id }
                    ).associateWith { UUID.randomUUID().toString() }

                fun mapped(id: String) = requireNotNull(ids[id])
                for (photo in data.photos) {
                    val dest = File(context.filesDir, "photos/$owner/${mapped(photo.id)}")
                    dest.parentFile?.mkdirs()
                    entries.getValue("photos/${photo.id}").copyTo(dest)
                    created += dest
                }
                for (cover in data.covers) {
                    val dest = File(context.filesDir, "book-covers/$owner/${mapped(cover.id)}")
                    dest.parentFile?.mkdirs()
                    entries.getValue("covers/${cover.id}").copyTo(dest)
                    created += dest
                }
                database.withTransaction { importBackup(database, owner, data, ids) }
                data.notes.size + data.topics.size + data.books.size
            } catch (e: Exception) {
                created.forEach { it.delete() }
                throw e
            } finally {
                directory.deleteRecursively()
            }
        }
}
