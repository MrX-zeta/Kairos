package com.luis.kairos.feature.settings

import com.luis.kairos.core.google.GoogleResult
import org.junit.Assert.assertEquals
import org.junit.Test

class NotebookNoticeTest {
    @Test
    fun `cada rechazo dice su causa y su código`() {
        val expected = mapOf(
            GoogleResult.Offline to NotebookNotice(NotebookNotice.Cause.OFFLINE),
            GoogleResult.Forbidden("WORKSPACE_ACCOUNT_NOT_SUPPORTED") to
                NotebookNotice(NotebookNotice.Cause.SCHOOL_ACCOUNT, "403 WORKSPACE_ACCOUNT_NOT_SUPPORTED"),
            GoogleResult.Forbidden() to NotebookNotice(NotebookNotice.Cause.SCHOOL_ACCOUNT, "403"),
            GoogleResult.Forbidden("SERVICE_DISABLED") to NotebookNotice(NotebookNotice.Cause.API_OFF, "403 SERVICE_DISABLED"),
            GoogleResult.Unavailable(404, "NOT_FOUND") to NotebookNotice(NotebookNotice.Cause.NEVER_OPENED, "404 NOT_FOUND"),
            GoogleResult.Unavailable(429) to NotebookNotice(NotebookNotice.Cause.REFUSED, "429"),
            GoogleResult.Unauthorized to NotebookNotice(NotebookNotice.Cause.REFUSED, "401"),
        )
        expected.forEach { (failure, notice) -> assertEquals(notice, failure.toNotice()) }
    }
}
