package com.issuehub.webhook.controller

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase.CreatePendingIssueCommand
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/webhooks/slack-events")
class SlackEventsController(
    private val managePendingIssue: ManagePendingIssueUseCase,
    private val objectMapper: ObjectMapper,
) {

    private val log = LoggerFactory.getLogger(javaClass)

    @PostMapping
    fun handleSlackEvent(@RequestBody payload: String): ResponseEntity<Any> {
        val json = objectMapper.readTree(payload)

        // Slack URL Verification Challenge
        if (json.has("challenge")) {
            val challenge = json.get("challenge").asText()
            return ResponseEntity.ok(mapOf("challenge" to challenge))
        }

        val eventType = json.path("event").path("type").asText()
        if (eventType == "message") {
            handleMessageEvent(json.path("event"))
        }

        return ResponseEntity.ok(mapOf("status" to "ok"))
    }

    private fun handleMessageEvent(event: JsonNode) {
        val channel = event.path("channel").asText()
        val text = event.path("text").asText()
        val ts = event.path("ts").asText()

        log.info("Slack message received: channel={}, ts={}", channel, ts)

        val command = CreatePendingIssueCommand(
            sourceType = "SLACK",
            sourceChannel = channel,
            sourceMessageId = ts,
            rawMessage = text,
        )

        managePendingIssue.createFromSlackEvent(command)
    }
}
