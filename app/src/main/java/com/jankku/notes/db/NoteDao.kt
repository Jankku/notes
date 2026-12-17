package com.jankku.notes.db

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.jankku.notes.db.model.Note

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, COALESCE(editedOn, createdOn) DESC")
    fun observeAll(): LiveData<List<Note>>

    @Query("SELECT * FROM notes")
    suspend fun getAll(): List<Note>

    @Query("SELECT count(*) FROM notes")
    suspend fun getCount(): Int

    @Query("UPDATE notes SET pinned=:pinned WHERE id=:id")
    suspend fun pin(id: Long, pinned: Boolean)

    @Transaction
    suspend fun pin(ids: List<Long>, pinned: Boolean) = ids.forEach { pin(it, pinned) }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: Note)

    @Insert
    suspend fun insert(notes: List<Note>)

    @Query("UPDATE notes SET title=:title, body=:body, editedOn=:editedOn WHERE id=:id")
    suspend fun update(id: Long, title: String, body: String, editedOn: Long)

    @Query("DELETE FROM notes WHERE id=:id")
    suspend fun delete(id: Long)

    @Transaction
    suspend fun delete(ids: List<Long>) = ids.forEach { delete(it) }

    @Query("DELETE FROM notes")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(notes: List<Note>) {
        deleteAll()
        insert(notes)
    }

    @Query(
        """
        SELECT notes.*
        FROM notes JOIN notes_fts
            ON notes.id == notes_fts.rowid
        WHERE notes_fts MATCH :query
        ORDER BY COALESCE(notes.editedOn, notes.createdOn) DESC
        """
    )
    fun search(query: String): LiveData<List<Note>>

    /** Matches in SQLite's offsets() format: "column term byteOffset byteSize ..." */
    @Query("SELECT offsets(notes_fts) FROM notes_fts WHERE rowid=:id AND notes_fts MATCH :query")
    suspend fun getMatchOffsets(id: Long, query: String): String?
}
