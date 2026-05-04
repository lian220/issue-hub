package com.issuehub.connector.port.inbound

import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationType
import com.issuehub.domain.model.Integration
import java.util.UUID

interface ManageIntegrationUseCase {

    fun findAll(): List<Integration>

    fun create(command: CreateIntegrationCommand): Integration

    fun update(command: UpdateIntegrationCommand): Integration

    fun delete(id: UUID)

    fun testConnection(id: UUID): ConnectionTestResult

    fun getN8nUrl(id: UUID): String

    data class CreateIntegrationCommand(
        val type: IntegrationType,
        val role: IntegrationRole,
        val config: Map<String, Any> = emptyMap(),
    )

    data class UpdateIntegrationCommand(
        val id: UUID,
        val config: Map<String, Any>? = null,
        val role: IntegrationRole? = null,
    )

    data class ConnectionTestResult(
        val success: Boolean,
        val message: String,
        val latencyMs: Long = 0,
    )
}
