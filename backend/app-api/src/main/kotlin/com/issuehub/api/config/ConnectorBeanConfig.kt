package com.issuehub.api.config

import com.issuehub.connector.port.inbound.ManageIntegrationUseCase
import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.issuehub.connector.port.outbound.CreateExternalIssuePort
import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.connector.port.outbound.PendingIssueRepository
import com.issuehub.connector.service.IntegrationService
import com.issuehub.connector.service.PendingIssueService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ConnectorBeanConfig {

    @Bean
    fun manageIntegrationUseCase(
        integrationRepository: IntegrationRepository,
        manageWorkflowPort: ManageWorkflowPort,
    ): ManageIntegrationUseCase = IntegrationService(integrationRepository, manageWorkflowPort)

    @Bean
    fun managePendingIssueUseCase(
        pendingIssueRepository: PendingIssueRepository,
        createExternalIssuePort: CreateExternalIssuePort,
    ): ManagePendingIssueUseCase = PendingIssueService(pendingIssueRepository, createExternalIssuePort)
}
