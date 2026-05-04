package com.issuehub.connector.port.outbound

import com.issuehub.domain.model.Integration
import java.util.UUID

interface IntegrationRepository {
    fun findAll(): List<Integration>
    fun findById(id: UUID): Integration?
    fun save(integration: Integration): Integration
    fun deleteById(id: UUID)
}
