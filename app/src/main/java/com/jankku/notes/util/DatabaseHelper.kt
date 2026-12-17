package com.jankku.notes.util

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.jankku.notes.db.NoteDatabase
import com.jankku.notes.db.model.Note
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Exporting and reading throw if they fail. */
class DatabaseHelper(private val context: Context) {
    private val database = NoteDatabase.getDatabase(context)

    suspend fun exportDB(userChosenUri: Uri) = withContext(Dispatchers.IO) {
        // Move pending writes from the write-ahead log to the database file
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use {
            if (it.moveToFirst() && it.getInt(0) != 0) throw IOException("Database is busy")
        }
        // The transaction keeps the file unchanged while it's being copied
        database.runInTransaction {
            val output = context.contentResolver.openOutputStream(userChosenUri)
                ?: throw IOException("Couldn't open $userChosenUri")
            output.use {
                context.getDatabasePath(NoteDatabase.DATABASE_NAME).inputStream()
                    .use { input -> input.copyTo(output) }
            }
        }
    }

    /** Reads the notes from an exported file without changing the current ones. */
    suspend fun readNotes(userChosenUri: Uri): List<Note> = withContext(Dispatchers.IO) {
        val file = context.getDatabasePath(IMPORT_DATABASE_NAME)
        context.deleteDatabase(IMPORT_DATABASE_NAME)
        try {
            val input = context.contentResolver.openInputStream(userChosenUri)
                ?: throw IOException("Couldn't open $userChosenUri")
            input.use { file.outputStream().use { output -> input.copyTo(output) } }
            checkIsNoteDatabase(file)

            // Opening through Room also migrates exports from older app versions
            val source = NoteDatabase.build(context, IMPORT_DATABASE_NAME)
            try {
                source.noteDao().getAll()
            } finally {
                source.close()
            }
        } finally {
            context.deleteDatabase(IMPORT_DATABASE_NAME)
        }
    }

    // Room would replace a corrupted or unversioned file with an empty database
    private fun checkIsNoteDatabase(file: File) {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE) {
            // Override the default handler, which deletes the file
        }.use { db ->
            if (db.version !in 1..NoteDatabase.VERSION) {
                throw IOException("Unsupported database version ${db.version}")
            }
            db.rawQuery("PRAGMA quick_check(1)", null).use {
                if (!it.moveToFirst() || it.getString(0) != "ok") {
                    throw IOException("Database is corrupted")
                }
            }
            db.rawQuery("SELECT count(*) FROM notes", null).use { it.moveToFirst() }
        }
    }

    private companion object {
        const val IMPORT_DATABASE_NAME = "import_database"
    }
}
