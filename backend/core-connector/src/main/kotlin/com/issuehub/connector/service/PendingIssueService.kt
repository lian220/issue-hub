package com.issuehub.connector.service

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase.CreatePendingIssueCommand
import com.issuehub.connector.port.outbound.CreateExternalIssuePort
import com.issuehub.connector.port.outbound.PendingIssueRepository
import com.issuehub.domain.enums.PendingIssueStatus
import com.issuehub.domain.exception.DomainException
import com.issuehub.domain.model.PendingIssue
import java.util.UUID

class PendingIssueService(
    private val pendingIssueRepository: PendingIssueRepository,
    private val createExternalIssuePort: CreateExternalIssuePort,
) : ManagePendingIssueUseCase {

    override fun findAllPending(): List<PendingIssue> =
        pendingIssueRepository.findByStatus(PendingIssueStatus.PENDING)

    override fun findById(id: UUID): PendingIssue =
        pendingIssueRepository.findById(id)
            ?: throw DomainException.EntityNotFound("PendingIssue", id)

    override fun confirm(id: UUID, confirmedBy: UUID): PendingIssue {
        val pending = findById(id)
        check(pending.status == PendingIssueStatus.PENDING) { "PENDING 상태만 확인 가능합니다" }

        val externalResult = createExternalIssuePort.createJiraIssue(pending)
        val confirmed = pending.confirm(confirmedBy, externalResult.issueId, externalResult.issueUrl)
        return pendingIssueRepository.save(confirmed)
    }

    override fun dismiss(id: UUID): PendingIssue {
        val pending = findById(id)
        check(pending.status == PendingIssueStatus.PENDING) { "PENDING 상태만 기각 가능합니다" }
        return pendingIssueRepository.save(pending.dismiss())
    }

    override fun createFromSlackEvent(command: CreatePendingIssueCommand): PendingIssue {
        command.sourceMessageId?.let { msgId ->
            pendingIssueRepository.findBySourceMessageId(msgId)?.let { return it }
        }

        val pendingIssue = PendingIssue(
            sourceType = command.sourceType,
            sourceChannel = command.sourceChannel,
            sourceMessageId = command.sourceMessageId,
            rawMessage = command.rawMessage,
            parsedTitle = command.parsedTitle,
            parsedDescription = command.parsedDescription,
            parsedPriority = command.parsedPriority,
            parsedComponent = command.parsedComponent,
            confidence = command.confidence,
        )
        return pendingIssueRepository.save(pendingIssue)
    }
}
