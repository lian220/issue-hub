package com.issuehub.persistence.repository

import com.issuehub.persistence.entity.PendingIssueJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface PendingIssueJpaRepository : JpaRepository<PendingIssueJpaEntity, UUID> {
    fun findByStatus(status: String): List<PendingIssueJpaEntity>
    fun findBySourceMessageId(sourceMessageId: String): PendingIssueJpaEntity?
}
