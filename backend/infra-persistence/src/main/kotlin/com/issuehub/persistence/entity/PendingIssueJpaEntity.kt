package com.issuehub.persistence.entity

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "pending_issues")
class PendingIssueJpaEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "source_type", nullable = false, length = 20)
    var sourceType: String = "",

    @Column(name = "source_channel", length = 100)
    var sourceChannel: String? = null,

    @Column(name = "source_message_id", length = 200, unique = true)
    var sourceMessageId: String? = null,

    @Column(name = "raw_message", nullable = false, columnDefinition = "TEXT")
    var rawMessage: String = "",

    @Column(name = "parsed_title", length = 500)
    var parsedTitle: String? = null,

    @Column(name = "parsed_description", columnDefinition = "TEXT")
    var parsedDescription: String? = null,

    @Column(name = "parsed_priority", length = 20)
    var parsedPriority: String? = null,

    @Column(name = "parsed_component", length = 100)
    var parsedComponent: String? = null,

    @Column(precision = 3, scale = 2)
    var confidence: BigDecimal? = null,

    @Column(nullable = false, length = 20)
    var status: String = "PENDING",

    @Column(name = "confirmed_by")
    var confirmedBy: UUID? = null,

    @Column(name = "external_issue_id", length = 200)
    var externalIssueId: String? = null,

    @Column(name = "external_issue_url", length = 500)
    var externalIssueUrl: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "confirmed_at")
    var confirmedAt: Instant? = null,
)
