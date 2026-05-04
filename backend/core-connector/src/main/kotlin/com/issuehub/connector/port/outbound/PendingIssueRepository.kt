package com.issuehub.connector.port.outbound

import com.issuehub.domain.enums.PendingIssueStatus
import com.issuehub.domain.model.PendingIssue
import java.util.UUID

interface PendingIssueRepository {
    fun findByStatus(status: PendingIssueStatus): List<PendingIssue>
    fun findById(id: UUID): PendingIssue?
    fun findBySourceMessageId(sourceMessageId: String): PendingIssue?
    fun save(pendingIssue: PendingIssue): PendingIssue
}
