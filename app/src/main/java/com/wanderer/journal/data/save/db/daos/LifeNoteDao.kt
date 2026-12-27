package com.wanderer.journal.data.save.db.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.wanderer.journal.data.save.db.entities.LifeNoteEntity
import com.wanderer.journal.data.save.db.entities.LifeNoteHistoryEntity
import com.wanderer.journal.data.save.db.entities.composite.union.LifeNoteWithCountUnionModel
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeNoteDao {
    @Query("SELECT COUNT(*) FROM lifeNotes")
    fun getLifeNoteCountFlow(): Flow<Int>

    /** 按现存历史版本计数，列表无需加载每个旧版本的正文。 */
    @Query(
        """
        SELECT n.*,
               (SELECT COUNT(*) FROM lifeNoteHistories h WHERE h.noteId = n.noteId) AS modificationCount
        FROM lifeNotes n
        WHERE :safeKeyword = ''
           OR n.insight LIKE '%' || :safeKeyword || '%' ESCAPE '/'
           OR n.elaboration LIKE '%' || :safeKeyword || '%' ESCAPE '/'
        ORDER BY n.dateTime DESC, n.noteId DESC
        """
    )
    fun getLifeNotes(safeKeyword: String): Flow<List<LifeNoteWithCountUnionModel>>

    @Query("SELECT * FROM lifeNoteHistories WHERE noteId = :noteId ORDER BY updateDateTime DESC, historyId DESC")
    fun getLifeNoteHistory(noteId: Long): Flow<List<LifeNoteHistoryEntity>>

    @Query("SELECT * FROM lifeNotes WHERE noteId = :id")
    suspend fun getLifeNoteById(id: Long): LifeNoteEntity?

    @Insert
    suspend fun insertLifeNote(entity: LifeNoteEntity): Long

    @Update
    suspend fun updateLifeNote(entity: LifeNoteEntity)

    @Insert
    suspend fun insertLifeNoteHistory(entity: LifeNoteHistoryEntity)

    /** 只在内容变化时归档旧版本。笔记已被删除时返回 false。 */
    @Transaction
    suspend fun modifyLifeNote(note: LifeNoteEntity): Boolean {
        val previous = getLifeNoteById(note.noteId) ?: return false
        if (previous.insight == note.insight && previous.elaboration == note.elaboration) return true

        insertLifeNoteHistory(
            LifeNoteHistoryEntity(
                noteId = previous.noteId,
                insight = previous.insight,
                elaboration = previous.elaboration,
                updateDateTime = previous.dateTime,
            )
        )
        updateLifeNote(note)
        return true
    }

    @Delete
    suspend fun deleteLifeNote(note: LifeNoteEntity)

    @Delete
    suspend fun deleteLifeNoteHistory(history: LifeNoteHistoryEntity)
}
