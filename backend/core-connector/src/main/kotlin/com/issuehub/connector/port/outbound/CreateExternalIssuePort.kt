package com.issuehub.connector.port.outbound

import com.issuehub.domain.model.PendingIssue

interface CreateExternalIssuePort {
    fun createJiraIssue(pendingIssue: PendingIssue): ExternalIssueResult

    data class ExternalIssueResult(
        val issueId: String,
        val issueUrl: String,
    )
}
