package com.issuehub.api.controller

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.issuehub.domain.model.PendingIssue
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1/pending-issues")
@PreAuthorize("hasRole('ADMIN')")
class PendingIssueController(
    private val managePendingIssue: ManagePendingIssueUseCase,
) {

    @GetMapping
    fun list(): ResponseEntity<List<PendingIssue>> =
        ResponseEntity.ok(managePendingIssue.findAllPending())

    @GetMapping("/{id}")
    fun getById(@PathVariable id: UUID): ResponseEntity<PendingIssue> =
        ResponseEntity.ok(managePendingIssue.findById(id))

    @PostMapping("/{id}/confirm")
    fun confirm(
        @PathVariable id: UUID,
        @AuthenticationPrincipal jwt: Jwt,
    ): ResponseEntity<PendingIssue> {
        val userId = UUID.fromString(jwt.subject)
        return ResponseEntity.ok(managePendingIssue.confirm(id, userId))
    }

    @PostMapping("/{id}/dismiss")
    fun dismiss(@PathVariable id: UUID): ResponseEntity<PendingIssue> =
        ResponseEntity.ok(managePendingIssue.dismiss(id))
}
