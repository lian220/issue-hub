package com.issuehub.connector.service

import com.issuehub.connector.port.inbound.ManageIntegrationUseCase.CreateIntegrationCommand
import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.enums.IntegrationType
import com.issuehub.domain.model.Integration
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.UUID

class IntegrationServiceTest {

    private val integrationRepository = mockk<IntegrationRepository>()
    private val manageWorkflowPort = mockk<ManageWorkflowPort>()
    private val sut = IntegrationService(integrationRepository, manageWorkflowPort)

    @Test
    fun `should create integration with n8n workflow when valid command given`() {
        val command = CreateIntegrationCommand(
            type = IntegrationType.JIRA,
            role = IntegrationRole.ISSUE_SOURCE,
            config = mapOf("projectKey" to "LIH"),
        )

        every { integrationRepository.save(any()) } answers { firstArg() }
        every { manageWorkflowPort.createCredential(any()) } returns "cred-123"
        every { manageWorkflowPort.createWorkflow(any()) } returns "wf-456"
        every { manageWorkflowPort.activateWorkflow("wf-456") } just runs

        val result = sut.create(command)

        assertEquals(IntegrationType.JIRA, result.type)
        assertEquals(IntegrationStatus.CONNECTED, result.status)
        assertEquals("wf-456", result.n8nWorkflowId)
        assertEquals("cred-123", result.n8nCredentialId)

        verify { manageWorkflowPort.activateWorkflow("wf-456") }
    }

    @Test
    fun `should delete integration and cleanup n8n resources when integration exists`() {
        val id = UUID.randomUUID()
        val existing = Integration(
            id = id,
            type = IntegrationType.SLACK,
            role = IntegrationRole.NOTIFICATION,
            n8nWorkflowId = "wf-789",
            n8nCredentialId = "cred-321",
        )

        every { integrationRepository.findById(id) } returns existing
        every { manageWorkflowPort.deleteWorkflow("wf-789") } just runs
        every { manageWorkflowPort.deleteCredential("cred-321") } just runs
        every { integrationRepository.deleteById(id) } just runs

        sut.delete(id)

        verify { manageWorkflowPort.deleteWorkflow("wf-789") }
        verify { manageWorkflowPort.deleteCredential("cred-321") }
        verify { integrationRepository.deleteById(id) }
    }
}
