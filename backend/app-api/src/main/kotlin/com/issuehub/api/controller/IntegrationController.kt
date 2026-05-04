package com.issuehub.api.controller

import com.issuehub.connector.port.inbound.ManageIntegrationUseCase
import com.issuehub.connector.port.inbound.ManageIntegrationUseCase.*
import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationType
import com.issuehub.domain.model.Integration
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1/integrations")
class IntegrationController(
    private val manageIntegration: ManageIntegrationUseCase,
) {

    @GetMapping
    fun list(): ResponseEntity<List<Integration>> =
        ResponseEntity.ok(manageIntegration.findAll())

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    fun create(@RequestBody request: CreateIntegrationRequest): ResponseEntity<Integration> {
        val command = CreateIntegrationCommand(
            type = request.type,
            role = request.role,
            config = request.config,
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(manageIntegration.create(command))
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    fun update(@PathVariable id: UUID, @RequestBody request: UpdateIntegrationRequest): ResponseEntity<Integration> {
        val command = UpdateIntegrationCommand(
            id = id,
            config = request.config,
            role = request.role,
        )
        return ResponseEntity.ok(manageIntegration.update(command))
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    fun delete(@PathVariable id: UUID): ResponseEntity<Void> {
        manageIntegration.delete(id)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/{id}/test")
    @PreAuthorize("hasRole('ADMIN')")
    fun testConnection(@PathVariable id: UUID): ResponseEntity<ConnectionTestResult> =
        ResponseEntity.ok(manageIntegration.testConnection(id))

    @GetMapping("/{id}/n8n-url")
    @PreAuthorize("hasRole('ADMIN')")
    fun getN8nUrl(@PathVariable id: UUID): ResponseEntity<Map<String, String>> =
        ResponseEntity.ok(mapOf("url" to manageIntegration.getN8nUrl(id)))

    data class CreateIntegrationRequest(
        val type: IntegrationType,
        val role: IntegrationRole,
        val config: Map<String, Any> = emptyMap(),
    )

    data class UpdateIntegrationRequest(
        val config: Map<String, Any>? = null,
        val role: IntegrationRole? = null,
    )
}
