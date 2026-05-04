package com.issuehub.n8n.adapter

import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.domain.enums.IntegrationType
import com.issuehub.domain.model.Integration
import com.issuehub.n8n.config.N8nProperties
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient

@Component
class N8nWorkflowAdapter(
    @Qualifier("n8nRestClient") private val restClient: RestClient,
    private val properties: N8nProperties,
) : ManageWorkflowPort {

    override fun createWorkflow(integration: Integration): String {
        val body = mapOf(
            "name" to "issuehub-${integration.type.name.lowercase()}-${integration.role.name.lowercase()}",
            "nodes" to emptyList<Any>(),
            "connections" to emptyMap<String, Any>(),
            "active" to false,
            "settings" to mapOf("executionOrder" to "v1"),
        )

        val response = restClient.post()
            .uri("/api/v1/workflows")
            .body(body)
            .retrieve()
            .body(Map::class.java)

        return response?.get("id")?.toString()
            ?: throw IllegalStateException("n8n 워크플로우 생성 실패")
    }

    override fun activateWorkflow(workflowId: String) {
        restClient.post()
            .uri("/api/v1/workflows/{id}/activate", workflowId)
            .retrieve()
            .toBodilessEntity()
    }

    override fun deactivateWorkflow(workflowId: String) {
        restClient.post()
            .uri("/api/v1/workflows/{id}/deactivate", workflowId)
            .retrieve()
            .toBodilessEntity()
    }

    override fun deleteWorkflow(workflowId: String) {
        restClient.delete()
            .uri("/api/v1/workflows/{id}", workflowId)
            .retrieve()
            .toBodilessEntity()
    }

    override fun getWorkflowEditorUrl(workflowId: String): String =
        "${properties.baseUrl}/workflow/$workflowId"

    override fun createCredential(integration: Integration): String {
        val body = mapOf(
            "name" to "issuehub-${integration.type.name.lowercase()}-credential",
            "type" to getCredentialType(integration),
            "data" to integration.config,
        )

        val response = restClient.post()
            .uri("/api/v1/credentials")
            .body(body)
            .retrieve()
            .body(Map::class.java)

        return response?.get("id")?.toString()
            ?: throw IllegalStateException("n8n credential 생성 실패")
    }

    override fun deleteCredential(credentialId: String) {
        restClient.delete()
            .uri("/api/v1/credentials/{id}", credentialId)
            .retrieve()
            .toBodilessEntity()
    }

    private fun getCredentialType(integration: Integration): String = when (integration.type) {
        IntegrationType.JIRA -> "jiraApi"
        IntegrationType.SLACK -> "slackApi"
        IntegrationType.GITHUB -> "githubApi"
        else -> "httpHeaderAuth"
    }
}
