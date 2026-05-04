package com.issuehub.persistence.adapter

import com.issuehub.connector.port.outbound.PendingIssueRepository
import com.issuehub.domain.enums.PendingIssueStatus
import com.issuehub.domain.model.PendingIssue
import com.issuehub.persistence.entity.PendingIssueJpaEntity
import com.issuehub.persistence.repository.PendingIssueJpaRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PendingIssuePersistenceAdapter(
    private val jpaRepository: PendingIssueJpaRepository,
) : PendingIssueRepository {

    override fun findByStatus(status: PendingIssueStatus): List<PendingIssue> =
        jpaRepository.findByStatus(status.name).map { it.toDomain() }

    override fun findById(id: UUID): PendingIssue? =
        jpaRepository.findById(id).orElse(null)?.toDomain()

    override fun findBySourceMessageId(sourceMessageId: String): PendingIssue? =
        jpaRepository.findBySourceMessageId(sourceMessageId)?.toDomain()

    override fun save(pendingIssue: PendingIssue): PendingIssue =
        jpaRepository.save(pendingIssue.toEntity()).toDomain()

    private fun PendingIssueJpaEntity.toDomain() = PendingIssue(
        id = id,
        sourceType = sourceType,
        sourceChannel = sourceChannel,
        sourceMessageId = sourceMessageId,
        rawMessage = rawMessage,
        parsedTitle = parsedTitle,
        parsedDescription = parsedDescription,
        parsedPriority = parsedPriority,
        parsedComponent = parsedComponent,
        confidence = confidence,
        status = PendingIssueStatus.valueOf(status),
        confirmedBy = confirmedBy,
        externalIssueId = externalIssueId,
        externalIssueUrl = externalIssueUrl,
        createdAt = createdAt,
        confirmedAt = confirmedAt,
    )

    private fun PendingIssue.toEntity() = PendingIssueJpaEntity(
        id = id,
        sourceType = sourceType,
        sourceChannel = sourceChannel,
        sourceMessageId = sourceMessageId,
        rawMessage = rawMessage,
        parsedTitle = parsedTitle,
        parsedDescription = parsedDescription,
        parsedPriority = parsedPriority,
        parsedComponent = parsedComponent,
        confidence = confidence,
        status = status.name,
        confirmedBy = confirmedBy,
        externalIssueId = externalIssueId,
        externalIssueUrl = externalIssueUrl,
        createdAt = createdAt,
        confirmedAt = confirmedAt,
    )
}
