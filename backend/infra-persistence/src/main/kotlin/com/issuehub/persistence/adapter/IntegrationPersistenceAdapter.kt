package com.issuehub.persistence.adapter

import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.enums.IntegrationType
import com.issuehub.domain.model.Integration
import com.issuehub.persistence.entity.IntegrationJpaEntity
import com.issuehub.persistence.repository.IntegrationJpaRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class IntegrationPersistenceAdapter(
    private val jpaRepository: IntegrationJpaRepository,
) : IntegrationRepository {

    override fun findAll(): List<Integration> =
        jpaRepository.findAll().map { it.toDomain() }

    override fun findById(id: UUID): Integration? =
        jpaRepository.findById(id).orElse(null)?.toDomain()

    override fun save(integration: Integration): Integration {
        val entity = integration.toEntity()
        return jpaRepository.save(entity).toDomain()
    }

    override fun deleteById(id: UUID) {
        jpaRepository.deleteById(id)
    }

    private fun IntegrationJpaEntity.toDomain() = Integration(
        id = id,
        type = IntegrationType.valueOf(type),
        role = IntegrationRole.valueOf(role),
        status = IntegrationStatus.valueOf(status),
        config = config,
        n8nWorkflowId = n8nWorkflowId,
        n8nCredentialId = n8nCredentialId,
        lastSyncAt = lastSyncAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun Integration.toEntity() = IntegrationJpaEntity(
        id = id,
        type = type.name,
        role = role.name,
        status = status.name,
        config = config,
        n8nWorkflowId = n8nWorkflowId,
        n8nCredentialId = n8nCredentialId,
        lastSyncAt = lastSyncAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
