package com.issuehub.n8n.adapter

import com.issuehub.connector.port.outbound.CreateExternalIssuePort
import com.issuehub.connector.port.outbound.CreateExternalIssuePort.ExternalIssueResult
import com.issuehub.domain.model.PendingIssue
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient

@Component
class N8nJiraIssueCreatorAdapter(
    @Qualifier("n8nRestClient") private val restClient: RestClient,
) : CreateExternalIssuePort {

    override fun createJiraIssue(pendingIssue: PendingIssue): ExternalIssueResult {
        val body = mapOf(
            "title" to (pendingIssue.parsedTitle ?: "Untitled Issue"),
            "description" to (pendingIssue.parsedDescription ?: pendingIssue.rawMessage),
            "priority" to (pendingIssue.parsedPriority ?: "MEDIUM"),
            "component" to pendingIssue.parsedComponent,
            "sourceMessageId" to pendingIssue.sourceMessageId,
        )

        val response = restClient.post()
            .uri("/webhook/jira-ticket-creator")
            .body(body)
            .retrieve()
            .body(Map::class.java)

        val issueId = response?.get("issueId")?.toString() ?: "unknown"
        val issueUrl = response?.get("issueUrl")?.toString() ?: ""

        return ExternalIssueResult(issueId, issueUrl)
    }
}
