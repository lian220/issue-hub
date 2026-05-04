package com.issuehub.connector.port.inbound

import com.issuehub.domain.model.PendingIssue
import java.math.BigDecimal
import java.util.UUID

interface ManagePendingIssueUseCase {

    fun findAllPending(): List<PendingIssue>

    fun findById(id: UUID): PendingIssue

    fun confirm(id: UUID, confirmedBy: UUID): PendingIssue

    fun dismiss(id: UUID): PendingIssue

    fun createFromSlackEvent(command: CreatePendingIssueCommand): PendingIssue

    data class CreatePendingIssueCommand(
        val sourceType: String,
        val sourceChannel: String?,
        val sourceMessageId: String?,
        val rawMessage: String,
        val parsedTitle: String? = null,
        val parsedDescription: String? = null,
        val parsedPriority: String? = null,
        val parsedComponent: String? = null,
        val confidence: BigDecimal? = null,
    )
}
