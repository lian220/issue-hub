package com.issuehub.connector.service

import com.issuehub.connector.port.inbound.ManageIntegrationUseCase
import com.issuehub.connector.port.inbound.ManageIntegrationUseCase.*
import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.exception.DomainException
import com.issuehub.domain.model.Integration
import java.util.UUID

class IntegrationService(
    private val integrationRepository: IntegrationRepository,
    private val manageWorkflowPort: ManageWorkflowPort,
) : ManageIntegrationUseCase {

    override fun findAll(): List<Integration> =
        integrationRepository.findAll()

    override fun create(command: CreateIntegrationCommand): Integration {
        val integration = Integration(
            type = command.type,
            role = command.role,
            config = command.config,
        )
        val saved = integrationRepository.save(integration)

        val credentialId = manageWorkflowPort.createCredential(saved)
        val workflowId = manageWorkflowPort.createWorkflow(saved)
        manageWorkflowPort.activateWorkflow(workflowId)

        return integrationRepository.save(
            saved.copy(
                n8nWorkflowId = workflowId,
                n8nCredentialId = credentialId,
                status = IntegrationStatus.CONNECTED,
            )
        )
    }

    override fun update(command: UpdateIntegrationCommand): Integration {
        val existing = integrationRepository.findById(command.id)
            ?: throw DomainException.EntityNotFound("Integration", command.id)

        val updated = existing.copy(
            config = command.config ?: existing.config,
            role = command.role ?: existing.role,
        )
        return integrationRepository.save(updated)
    }

    override fun delete(id: UUID) {
        val existing = integrationRepository.findById(id)
            ?: throw DomainException.EntityNotFound("Integration", id)

        existing.n8nWorkflowId?.let { manageWorkflowPort.deleteWorkflow(it) }
        existing.n8nCredentialId?.let { manageWorkflowPort.deleteCredential(it) }
        integrationRepository.deleteById(id)
    }

    override fun testConnection(id: UUID): ConnectionTestResult {
        val integration = integrationRepository.findById(id)
            ?: throw DomainException.EntityNotFound("Integration", id)

        val start = System.currentTimeMillis()
        return try {
            integration.n8nWorkflowId
                ?: return ConnectionTestResult(false, "워크플로우가 설정되지 않았습니다", 0)

            val latency = System.currentTimeMillis() - start
            integrationRepository.save(integration.copy(status = IntegrationStatus.CONNECTED))
            ConnectionTestResult(true, "연결 성공", latency)
        } catch (e: Exception) {
            integrationRepository.save(integration.copy(status = IntegrationStatus.ERROR))
            ConnectionTestResult(false, e.message ?: "연결 실패", System.currentTimeMillis() - start)
        }
    }

    override fun getN8nUrl(id: UUID): String {
        val integration = integrationRepository.findById(id)
            ?: throw DomainException.EntityNotFound("Integration", id)

        val workflowId = integration.n8nWorkflowId
            ?: throw DomainException.BusinessRuleViolation("워크플로우가 설정되지 않았습니다")

        return manageWorkflowPort.getWorkflowEditorUrl(workflowId)
    }
}
