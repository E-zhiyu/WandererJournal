package com.wanderer.journal.data.save.db.services

import android.content.Context
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.daos.LifeNoteDao
import com.wanderer.journal.data.save.db.daos.escapeForLike
import com.wanderer.journal.data.save.db.entities.LifeNoteEntity
import com.wanderer.journal.data.save.db.entities.LifeNoteHistoryEntity
import java.time.LocalDateTime

/** 人生笔记和修改历史的读写入口。 */
internal class LifeNoteService(private val dao: LifeNoteDao) {
    constructor(context: Context) : this(DiaryDb.getInstance(context).lifeNoteDao())

    fun count() = dao.getLifeNoteCountFlow()

    fun notes(keyword: String) = dao.getLifeNotes(keyword.trim().escapeForLike())

    fun history(noteId: Long) = dao.getLifeNoteHistory(noteId)

    suspend fun load(noteId: Long) = dao.getLifeNoteById(noteId)

    suspend fun save(noteId: Long?, insight: String, elaboration: String): Boolean {
        require(insight.isNotBlank())
        val note = LifeNoteEntity(
            noteId = noteId ?: 0,
            insight = insight.trim(),
            elaboration = elaboration.trim(),
            dateTime = LocalDateTime.now(),
        )
        if (noteId != null) return dao.modifyLifeNote(note)
        dao.insertLifeNote(note)
        return true
    }

    suspend fun delete(note: LifeNoteEntity) = dao.deleteLifeNote(note)

    suspend fun deleteHistory(history: LifeNoteHistoryEntity) = dao.deleteLifeNoteHistory(history)
}
