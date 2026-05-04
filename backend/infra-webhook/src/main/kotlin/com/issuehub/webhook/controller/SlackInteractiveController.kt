package com.issuehub.webhook.controller

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/webhooks/slack-interactive")
class SlackInteractiveController(
    private val managePendingIssue: ManagePendingIssueUseCase,
    private val objectMapper: ObjectMapper,
) {

    private val log = LoggerFactory.getLogger(javaClass)

    @PostMapping
    fun handleInteraction(@RequestParam payload: String): ResponseEntity<Map<String, String>> {
        val json = objectMapper.readTree(payload)

        val actionId = json.path("actions").path(0).path("action_id").asText()
        val pendingIssueId = json.path("actions").path(0).path("value").asText()
        val userId = json.path("user").path("id").asText()

        log.info("Slack interactive: action={}, pendingIssueId={}, user={}", actionId, pendingIssueId, userId)

        when (actionId) {
            "confirm_issue" -> {
                val id = UUID.fromString(pendingIssueId)
                managePendingIssue.confirm(id, UUID.randomUUID())
                return ResponseEntity.ok(mapOf("text" to "이슈가 확정되었습니다."))
            }
            "dismiss_issue" -> {
                val id = UUID.fromString(pendingIssueId)
                managePendingIssue.dismiss(id)
                return ResponseEntity.ok(mapOf("text" to "이슈가 무시되었습니다."))
            }
        }

        return ResponseEntity.ok(mapOf("text" to "알 수 없는 액션입니다."))
    }
}
