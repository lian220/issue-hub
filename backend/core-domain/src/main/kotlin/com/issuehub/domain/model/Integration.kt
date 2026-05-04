package com.issuehub.domain.model

import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.enums.IntegrationType
import java.time.Instant
import java.util.UUID

data class Integration(
    val id: UUID = UUID.randomUUID(),
    val type: IntegrationType,
    val role: IntegrationRole,
    val status: IntegrationStatus = IntegrationStatus.DISCONNECTED,
    val config: Map<String, Any> = emptyMap(),
    val n8nWorkflowId: String? = null,
    val n8nCredentialId: String? = null,
    val lastSyncAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)
