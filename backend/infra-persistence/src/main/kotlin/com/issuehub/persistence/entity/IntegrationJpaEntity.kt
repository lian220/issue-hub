package com.issuehub.persistence.entity

import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "integrations")
class IntegrationJpaEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false, length = 20)
    var type: String = "",

    @Column(nullable = false, length = 20)
    var role: String = "",

    @Column(nullable = false, length = 20)
    var status: String = "DISCONNECTED",

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    var config: Map<String, Any> = emptyMap(),

    @Column(name = "n8n_workflow_id", length = 100)
    var n8nWorkflowId: String? = null,

    @Column(name = "n8n_credential_id", length = 100)
    var n8nCredentialId: String? = null,

    @Column(name = "last_sync_at")
    var lastSyncAt: Instant? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
)
