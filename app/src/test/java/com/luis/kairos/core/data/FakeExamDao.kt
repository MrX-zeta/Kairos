package com.luis.kairos.core.data

import com.luis.kairos.core.database.ExamDao
import com.luis.kairos.core.database.ExamEntity
import com.luis.kairos.core.database.ExamWithSubject
import com.luis.kairos.core.database.SubjectEntity
import com.luis.kairos.core.database.SubjectWithTimes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal val SUBJECT_ROW = SubjectWithTimes(
    SubjectEntity(
        id = 5, name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE, teacher = null, createdAt = 0,
    ),
    times = emptyList(),
)

internal class FakeExamDao : ExamDao {
    private val rows = MutableStateFlow(emptyList<ExamEntity>())

    override fun observeActive() = rows.map { rows ->
        rows.filter { it.archivedAt == null }.map { ExamWithSubject(it, SUBJECT_ROW) }
    }

    override fun observePrevious(today: Long) = rows.map { rows ->
        rows.filter { it.archivedAt != null || it.date < today }.map { ExamWithSubject(it, SUBJECT_ROW) }
    }

    override suspend fun find(id: Long) = rows.value.find { it.id == id }

    override suspend fun upsert(exam: ExamEntity): Long {
        val id = if (exam.id == 0L) rows.value.size + 1L else exam.id
        rows.update { rows -> rows.filter { it.id != id } + exam.copy(id = id) }
        return if (exam.id == 0L) id else -1
    }

    override suspend fun setArchivedAt(id: Long, archivedAt: Long?) =
        rows.update { rows -> rows.map { if (it.id == id) it.copy(archivedAt = archivedAt) else it } }

    override suspend fun releaseDrafts(id: Long) = Unit

    override suspend fun delete(id: Long) = rows.update { rows -> rows.filter { it.id != id } }
}
