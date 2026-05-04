package com.issuehub.domain.model

import com.issuehub.domain.enums.PendingIssueStatus
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class PendingIssue(
    val id: UUID = UUID.randomUUID(),
    val sourceType: String,
    val sourceChannel: String? = null,
    val sourceMessageId: String? = null,
    val rawMessage: String,
    val parsedTitle: String? = null,
    val parsedDescription: String? = null,
    val parsedPriority: String? = null,
    val parsedComponent: String? = null,
    val confidence: BigDecimal? = null,
    val status: PendingIssueStatus = PendingIssueStatus.PENDING,
    val confirmedBy: UUID? = null,
    val externalIssueId: String? = null,
    val externalIssueUrl: String? = null,
    val createdAt: Instant = Instant.now(),
    val confirmedAt: Instant? = null,
) {
    fun confirm(confirmedBy: UUID, externalIssueId: String, externalIssueUrl: String): PendingIssue =
        copy(
            status = PendingIssueStatus.CONFIRMED,
            confirmedBy = confirmedBy,
            externalIssueId = externalIssueId,
            externalIssueUrl = externalIssueUrl,
            confirmedAt = Instant.now(),
        )

    fun dismiss(): PendingIssue =
        copy(status = PendingIssueStatus.DISMISSED)
}
