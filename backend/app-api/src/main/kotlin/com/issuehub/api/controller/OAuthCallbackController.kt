package com.issuehub.api.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/oauth/callback")
class OAuthCallbackController {

    @GetMapping("/jira")
    fun jiraCallback(
        @RequestParam code: String,
        @RequestParam state: String,
    ): ResponseEntity<Map<String, String>> {
        // TODO: state CSRF 검증
        // TODO: code로 Jira access token 교환
        // TODO: integrations.config에 암호화 저장
        return ResponseEntity.ok(mapOf(
            "status" to "success",
            "provider" to "jira",
            "message" to "OAuth 연동 완료. 이 창을 닫아주세요.",
        ))
    }

    @GetMapping("/slack")
    fun slackCallback(
        @RequestParam code: String,
        @RequestParam state: String,
    ): ResponseEntity<Map<String, String>> {
        // TODO: state CSRF 검증
        // TODO: code로 Slack access token 교환
        // TODO: integrations.config에 암호화 저장
        return ResponseEntity.ok(mapOf(
            "status" to "success",
            "provider" to "slack",
            "message" to "OAuth 연동 완료. 이 창을 닫아주세요.",
        ))
    }
}
