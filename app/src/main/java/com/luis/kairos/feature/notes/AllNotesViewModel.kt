package com.luis.kairos.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.NoteCount
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.minutes
import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SubjectNotes(val subject: Subject, val count: Int, val hasSyllabus: Boolean, val examInDays: Int?)

internal data class AllNotesUiState(val subjects: List<SubjectNotes>, val now: LocalDateTime) {
    /** Nula si ninguna materia tiene horario. */
    val last: LastClass? = subjects.map { it.subject }.lastClass(now)
}

/** En el orden de [subjects], el mismo de Sesiones. */
internal fun allNotesUiState(subjects: List<Subject>, exams: List<UpcomingExam>, counts: List<NoteCount>, now: LocalDateTime): AllNotesUiState {
    val bySubject = counts.associateBy { it.subjectId }
    return AllNotesUiState(
        subjects.map { subject ->
            val count = bySubject[subject.id]
            SubjectNotes(
                subject,
                count?.total ?: 0,
                count?.hasSyllabus == true,
                exams.filter { it.exam.subject.id == subject.id }.minOfOrNull { it.daysLeft },
            )
        },
        now,
    )
}

class AllNotesViewModel(subjects: Flow<List<Subject>>, exams: Flow<List<UpcomingExam>>, counts: Flow<List<NoteCount>>, clock: Clock) : ViewModel() {
    /** Nulo mientras se lee. */
    internal val uiState: StateFlow<AllNotesUiState?> = combine(subjects, exams, counts, clock.minutes(), ::allNotesUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
