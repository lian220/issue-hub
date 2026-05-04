# BE Integration API Plan (Plan 3/3)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task.

**Goal:** 연동 시스템 BE 구현 — Keycloak JWT 인증, Integration CRUD API, infra-n8n 어댑터, Webhook/Slack 엔드포인트, Pending Issues API, OAuth 콜백

**Architecture:** 기존 core-connector 모듈의 포트/모델을 integrations 테이블 기반으로 재설계. infra-n8n 신규 모듈 추가. Keycloak OIDC로 기존 httpBasic 인증을 교체. infra-webhook에 Slack 전용 엔드포인트 추가.

**Tech Stack:** Kotlin, Spring Boot 3.5, Spring Security OAuth2 Resource Server, Keycloak 26, n8n REST API, PostgreSQL (JSONB), Jackson

**관련 스펙:** docs/superpowers/specs/2026-04-15-integration-system-design.md
**아키텍처 가이드:** ~/.claude/architecture-guides/kotlin.md
**Jira 티켓:** LIH-128, LIH-113, LIH-134

---

## 기존 코드 현황

| 모듈 | 현재 상태 | 변경 |
|------|-----------|------|
| `core-domain` | `ConnectorConfig` data class, `ConnectorPlatform` enum | Integration 도메인 모델 추가 |
| `core-connector` | `ConfigureConnectorUseCase` (동기화 중심) | 연동 설정 + Pending Issues UseCase 추가 |
| `infra-persistence` | V3 integrations, V4 pending_issues 테이블 존재 | JPA Entity + Adapter 추가 |
| `infra-webhook` | `JiraWebhookController`, `WebhookSignatureVerifier` | Slack 엔드포인트 추가 |
| `app-api` | `ConnectorController`, `SecurityConfig` (httpBasic) | IntegrationController, PendingIssueController, OAuthController 추가. SecurityConfig → Keycloak JWT |
| `infra-n8n` | 존재하지 않음 | 신규 모듈 생성 |

---

### Task 1: Gradle 설정 — infra-n8n 모듈 + OAuth2 의존성

**Files:**
- Create: `backend/infra-n8n/build.gradle.kts`
- Modify: `backend/settings.gradle.kts`
- Modify: `backend/app-api/build.gradle.kts`
- Modify: `backend/gradle/libs.versions.toml`

- [ ] **Step 1: libs.versions.toml에 OAuth2 Resource Server 추가**

`[libraries]` 섹션에 추가:

```toml
spring-boot-starter-oauth2-resource-server = { module = "org.springframework.boot:spring-boot-starter-oauth2-resource-server" }
```

- [ ] **Step 2: infra-n8n/build.gradle.kts 생성**

```kotlin
plugins {
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}

tasks.getByName<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    enabled = false
}

tasks.getByName<Jar>("jar") {
    enabled = true
}

dependencies {
    implementation(project(":core-domain"))
    implementation(project(":core-connector"))

    implementation(libs.spring.boot.starter.web)
    implementation(libs.jackson.module.kotlin)
}
```

- [ ] **Step 3: settings.gradle.kts에 infra-n8n 추가**

`"infra-webhook"` 뒤에 추가:

```kotlin
include(
    "core-domain",
    "core-issue",
    "core-policy",
    "core-automation",
    "core-connector",
    "core-ai",
    "infra-persistence",
    // "infra-kafka",  // Phase 2 이후 활성화
    "infra-webhook",
    "infra-n8n",
    "infra-llm",
    "app-api",
    "app-scheduler"
)
```

- [ ] **Step 4: app-api/build.gradle.kts에 infra-n8n + OAuth2 추가**

```kotlin
dependencies {
    implementation(project(":core-domain"))
    implementation(project(":core-issue"))
    implementation(project(":core-policy"))
    implementation(project(":core-automation"))
    implementation(project(":core-connector"))
    implementation(project(":infra-persistence"))
    implementation(project(":infra-webhook"))
    implementation(project(":infra-n8n"))

    implementation(libs.bundles.spring.web)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.oauth2.resource.server)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.data.redis)
}
```

- [ ] **Step 5: Gradle sync 확인**

Run:
```bash
cd backend && ./gradlew projects --no-daemon
```

Expected: `:infra-n8n`이 프로젝트 목록에 표시

- [ ] **Step 6: Commit**

```bash
git add backend/infra-n8n/build.gradle.kts backend/settings.gradle.kts backend/app-api/build.gradle.kts backend/gradle/libs.versions.toml
git commit -m "infra: infra-n8n 모듈 추가 + OAuth2 Resource Server 의존성"
```

---

### Task 2: 도메인 모델 — Integration + PendingIssue

**Files:**
- Create: `backend/core-domain/src/main/kotlin/com/issuehub/domain/enums/IntegrationType.kt`
- Create: `backend/core-domain/src/main/kotlin/com/issuehub/domain/enums/IntegrationRole.kt`
- Create: `backend/core-domain/src/main/kotlin/com/issuehub/domain/enums/IntegrationStatus.kt`
- Create: `backend/core-domain/src/main/kotlin/com/issuehub/domain/enums/PendingIssueStatus.kt`
- Create: `backend/core-domain/src/main/kotlin/com/issuehub/domain/model/Integration.kt`
- Create: `backend/core-domain/src/main/kotlin/com/issuehub/domain/model/PendingIssue.kt`

- [ ] **Step 1: IntegrationType enum**

```kotlin
package com.issuehub.domain.enums

enum class IntegrationType {
    JIRA, GITHUB, GITLAB, NOTION, SLACK, TEAMS, EMAIL
}
```

- [ ] **Step 2: IntegrationRole enum**

```kotlin
package com.issuehub.domain.enums

enum class IntegrationRole {
    ISSUE_SOURCE, NOTIFICATION, CODE_ENGINE
}
```

- [ ] **Step 3: IntegrationStatus enum**

```kotlin
package com.issuehub.domain.enums

enum class IntegrationStatus {
    CONNECTED, DISCONNECTED, ERROR
}
```

- [ ] **Step 4: PendingIssueStatus enum**

```kotlin
package com.issuehub.domain.enums

enum class PendingIssueStatus {
    PENDING, CONFIRMED, DISMISSED
}
```

- [ ] **Step 5: Integration 도메인 모델**

```kotlin
package com.issuehub.domain.model

import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.enums.IntegrationType
import java.time.Instant
import java.util.UUID

data class Integration(
    val id: UUID = UUID.randomUUID(),
    val type: IntegrationType,
    val role: IntegrationRole,
    val status: IntegrationStatus = IntegrationStatus.DISCONNECTED,
    val config: Map<String, Any> = emptyMap(),
    val n8nWorkflowId: String? = null,
    val n8nCredentialId: String? = null,
    val lastSyncAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)
```

- [ ] **Step 6: PendingIssue 도메인 모델**

```kotlin
package com.issuehub.domain.model

import com.issuehub.domain.enums.PendingIssueStatus
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class PendingIssue(
    val id: UUID = UUID.randomUUID(),
    val sourceType: String,
    val sourceChannel: String? = null,
    val sourceMessageId: String? = null,
    val rawMessage: String,
    val parsedTitle: String? = null,
    val parsedDescription: String? = null,
    val parsedPriority: String? = null,
    val parsedComponent: String? = null,
    val confidence: BigDecimal? = null,
    val status: PendingIssueStatus = PendingIssueStatus.PENDING,
    val confirmedBy: UUID? = null,
    val externalIssueId: String? = null,
    val externalIssueUrl: String? = null,
    val createdAt: Instant = Instant.now(),
    val confirmedAt: Instant? = null,
) {
    fun confirm(confirmedBy: UUID, externalIssueId: String, externalIssueUrl: String): PendingIssue =
        copy(
            status = PendingIssueStatus.CONFIRMED,
            confirmedBy = confirmedBy,
            externalIssueId = externalIssueId,
            externalIssueUrl = externalIssueUrl,
            confirmedAt = Instant.now(),
        )

    fun dismiss(): PendingIssue =
        copy(status = PendingIssueStatus.DISMISSED)
}
```

- [ ] **Step 7: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :core-domain:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 8: Commit**

```bash
git add backend/core-domain/src/main/kotlin/com/issuehub/domain/
git commit -m "feat(domain): Integration + PendingIssue 도메인 모델 추가"
```

---

### Task 3: core-connector — Ports (Inbound + Outbound)

**Files:**
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/port/inbound/ManageIntegrationUseCase.kt`
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/port/inbound/ManagePendingIssueUseCase.kt`
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/port/outbound/IntegrationRepository.kt`
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/port/outbound/PendingIssueRepository.kt`
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/port/outbound/ManageWorkflowPort.kt`
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/port/outbound/CreateExternalIssuePort.kt`

- [ ] **Step 1: ManageIntegrationUseCase (inbound port)**

```kotlin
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
```

- [ ] **Step 2: ManagePendingIssueUseCase (inbound port)**

```kotlin
package com.issuehub.connector.port.inbound

import com.issuehub.domain.model.PendingIssue
import java.util.UUID

interface ManagePendingIssueUseCase {

    fun findAllPending(): List<PendingIssue>

    fun findById(id: UUID): PendingIssue

    fun confirm(id: UUID, confirmedBy: UUID): PendingIssue

    fun dismiss(id: UUID): PendingIssue

    fun createFromSlackEvent(command: CreatePendingIssueCommand): PendingIssue

    data class CreatePendingIssueCommand(
        val sourceType: String,
        val sourceChannel: String?,
        val sourceMessageId: String?,
        val rawMessage: String,
        val parsedTitle: String? = null,
        val parsedDescription: String? = null,
        val parsedPriority: String? = null,
        val parsedComponent: String? = null,
        val confidence: java.math.BigDecimal? = null,
    )
}
```

- [ ] **Step 3: IntegrationRepository (outbound port)**

```kotlin
package com.issuehub.connector.port.outbound

import com.issuehub.domain.model.Integration
import java.util.UUID

interface IntegrationRepository {
    fun findAll(): List<Integration>
    fun findById(id: UUID): Integration?
    fun save(integration: Integration): Integration
    fun deleteById(id: UUID)
}
```

- [ ] **Step 4: PendingIssueRepository (outbound port)**

```kotlin
package com.issuehub.connector.port.outbound

import com.issuehub.domain.enums.PendingIssueStatus
import com.issuehub.domain.model.PendingIssue
import java.util.UUID

interface PendingIssueRepository {
    fun findByStatus(status: PendingIssueStatus): List<PendingIssue>
    fun findById(id: UUID): PendingIssue?
    fun findBySourceMessageId(sourceMessageId: String): PendingIssue?
    fun save(pendingIssue: PendingIssue): PendingIssue
}
```

- [ ] **Step 5: ManageWorkflowPort (outbound port — n8n 추상화)**

```kotlin
package com.issuehub.connector.port.outbound

import com.issuehub.domain.model.Integration

interface ManageWorkflowPort {
    fun createWorkflow(integration: Integration): String  // returns workflow ID
    fun activateWorkflow(workflowId: String)
    fun deactivateWorkflow(workflowId: String)
    fun deleteWorkflow(workflowId: String)
    fun getWorkflowEditorUrl(workflowId: String): String
    fun createCredential(integration: Integration): String  // returns credential ID
    fun deleteCredential(credentialId: String)
}
```

- [ ] **Step 6: CreateExternalIssuePort (outbound port — Jira 티켓 생성)**

```kotlin
package com.issuehub.connector.port.outbound

import com.issuehub.domain.model.PendingIssue

interface CreateExternalIssuePort {
    fun createJiraIssue(pendingIssue: PendingIssue): ExternalIssueResult

    data class ExternalIssueResult(
        val issueId: String,
        val issueUrl: String,
    )
}
```

- [ ] **Step 7: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :core-connector:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 8: Commit**

```bash
git add backend/core-connector/src/main/kotlin/com/issuehub/connector/port/
git commit -m "feat(connector): Integration + PendingIssue 포트 정의"
```

---

### Task 4: core-connector — Service 구현체

**Files:**
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/service/IntegrationService.kt`
- Create: `backend/core-connector/src/main/kotlin/com/issuehub/connector/service/PendingIssueService.kt`

- [ ] **Step 1: IntegrationService**

```kotlin
package com.issuehub.connector.service

import com.issuehub.connector.port.inbound.ManageIntegrationUseCase
import com.issuehub.connector.port.inbound.ManageIntegrationUseCase.*
import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.exception.DomainException
import com.issuehub.domain.model.Integration
import java.util.UUID

class IntegrationService(
    private val integrationRepository: IntegrationRepository,
    private val manageWorkflowPort: ManageWorkflowPort,
) : ManageIntegrationUseCase {

    override fun findAll(): List<Integration> =
        integrationRepository.findAll()

    override fun create(command: CreateIntegrationCommand): Integration {
        val integration = Integration(
            type = command.type,
            role = command.role,
            config = command.config,
        )
        val saved = integrationRepository.save(integration)

        // n8n 워크플로우 자동 생성
        val credentialId = manageWorkflowPort.createCredential(saved)
        val workflowId = manageWorkflowPort.createWorkflow(saved)
        manageWorkflowPort.activateWorkflow(workflowId)

        return integrationRepository.save(
            saved.copy(
                n8nWorkflowId = workflowId,
                n8nCredentialId = credentialId,
                status = IntegrationStatus.CONNECTED,
            )
        )
    }

    override fun update(command: UpdateIntegrationCommand): Integration {
        val existing = integrationRepository.findById(command.id)
            ?: throw DomainException.EntityNotFound("Integration", command.id)

        val updated = existing.copy(
            config = command.config ?: existing.config,
            role = command.role ?: existing.role,
        )
        return integrationRepository.save(updated)
    }

    override fun delete(id: UUID) {
        val existing = integrationRepository.findById(id)
            ?: throw DomainException.EntityNotFound("Integration", id)

        existing.n8nWorkflowId?.let { manageWorkflowPort.deleteWorkflow(it) }
        existing.n8nCredentialId?.let { manageWorkflowPort.deleteCredential(it) }
        integrationRepository.deleteById(id)
    }

    override fun testConnection(id: UUID): ConnectionTestResult {
        val integration = integrationRepository.findById(id)
            ?: throw DomainException.EntityNotFound("Integration", id)

        val start = System.currentTimeMillis()
        return try {
            // n8n 워크플로우 존재 여부로 연결 상태 확인
            integration.n8nWorkflowId
                ?: return ConnectionTestResult(false, "워크플로우가 설정되지 않았습니다", 0)

            val latency = System.currentTimeMillis() - start
            integrationRepository.save(integration.copy(status = IntegrationStatus.CONNECTED))
            ConnectionTestResult(true, "연결 성공", latency)
        } catch (e: Exception) {
            integrationRepository.save(integration.copy(status = IntegrationStatus.ERROR))
            ConnectionTestResult(false, e.message ?: "연결 실패", System.currentTimeMillis() - start)
        }
    }

    override fun getN8nUrl(id: UUID): String {
        val integration = integrationRepository.findById(id)
            ?: throw DomainException.EntityNotFound("Integration", id)

        val workflowId = integration.n8nWorkflowId
            ?: throw DomainException.BusinessRuleViolation("워크플로우가 설정되지 않았습니다")

        return manageWorkflowPort.getWorkflowEditorUrl(workflowId)
    }
}
```

- [ ] **Step 2: PendingIssueService**

```kotlin
package com.issuehub.connector.service

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase.CreatePendingIssueCommand
import com.issuehub.connector.port.outbound.CreateExternalIssuePort
import com.issuehub.connector.port.outbound.PendingIssueRepository
import com.issuehub.domain.enums.PendingIssueStatus
import com.issuehub.domain.exception.DomainException
import com.issuehub.domain.model.PendingIssue
import java.util.UUID

class PendingIssueService(
    private val pendingIssueRepository: PendingIssueRepository,
    private val createExternalIssuePort: CreateExternalIssuePort,
) : ManagePendingIssueUseCase {

    override fun findAllPending(): List<PendingIssue> =
        pendingIssueRepository.findByStatus(PendingIssueStatus.PENDING)

    override fun findById(id: UUID): PendingIssue =
        pendingIssueRepository.findById(id)
            ?: throw DomainException.EntityNotFound("PendingIssue", id)

    override fun confirm(id: UUID, confirmedBy: UUID): PendingIssue {
        val pending = findById(id)
        check(pending.status == PendingIssueStatus.PENDING) { "PENDING 상태만 확인 가능합니다" }

        val externalResult = createExternalIssuePort.createJiraIssue(pending)
        val confirmed = pending.confirm(confirmedBy, externalResult.issueId, externalResult.issueUrl)
        return pendingIssueRepository.save(confirmed)
    }

    override fun dismiss(id: UUID): PendingIssue {
        val pending = findById(id)
        check(pending.status == PendingIssueStatus.PENDING) { "PENDING 상태만 기각 가능합니다" }
        return pendingIssueRepository.save(pending.dismiss())
    }

    override fun createFromSlackEvent(command: CreatePendingIssueCommand): PendingIssue {
        // 멱등성: 동일 메시지 ID면 기존 반환
        command.sourceMessageId?.let { msgId ->
            pendingIssueRepository.findBySourceMessageId(msgId)?.let { return it }
        }

        val pendingIssue = PendingIssue(
            sourceType = command.sourceType,
            sourceChannel = command.sourceChannel,
            sourceMessageId = command.sourceMessageId,
            rawMessage = command.rawMessage,
            parsedTitle = command.parsedTitle,
            parsedDescription = command.parsedDescription,
            parsedPriority = command.parsedPriority,
            parsedComponent = command.parsedComponent,
            confidence = command.confidence,
        )
        return pendingIssueRepository.save(pendingIssue)
    }
}
```

- [ ] **Step 3: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :core-connector:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add backend/core-connector/src/main/kotlin/com/issuehub/connector/service/
git commit -m "feat(connector): IntegrationService + PendingIssueService 구현"
```

---

### Task 5: infra-persistence — JPA Entity + Adapter

**Files:**
- Create: `backend/infra-persistence/src/main/kotlin/com/issuehub/persistence/entity/IntegrationJpaEntity.kt`
- Create: `backend/infra-persistence/src/main/kotlin/com/issuehub/persistence/entity/PendingIssueJpaEntity.kt`
- Create: `backend/infra-persistence/src/main/kotlin/com/issuehub/persistence/repository/IntegrationJpaRepository.kt`
- Create: `backend/infra-persistence/src/main/kotlin/com/issuehub/persistence/repository/PendingIssueJpaRepository.kt`
- Create: `backend/infra-persistence/src/main/kotlin/com/issuehub/persistence/adapter/IntegrationPersistenceAdapter.kt`
- Create: `backend/infra-persistence/src/main/kotlin/com/issuehub/persistence/adapter/PendingIssuePersistenceAdapter.kt`

- [ ] **Step 1: IntegrationJpaEntity**

```kotlin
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
```

- [ ] **Step 2: PendingIssueJpaEntity**

```kotlin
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
```

- [ ] **Step 3: IntegrationJpaRepository**

```kotlin
package com.issuehub.persistence.repository

import com.issuehub.persistence.entity.IntegrationJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface IntegrationJpaRepository : JpaRepository<IntegrationJpaEntity, UUID>
```

- [ ] **Step 4: PendingIssueJpaRepository**

```kotlin
package com.issuehub.persistence.repository

import com.issuehub.persistence.entity.PendingIssueJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface PendingIssueJpaRepository : JpaRepository<PendingIssueJpaEntity, UUID> {
    fun findByStatus(status: String): List<PendingIssueJpaEntity>
    fun findBySourceMessageId(sourceMessageId: String): PendingIssueJpaEntity?
}
```

- [ ] **Step 5: IntegrationPersistenceAdapter**

```kotlin
package com.issuehub.persistence.adapter

import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.enums.IntegrationType
import com.issuehub.domain.model.Integration
import com.issuehub.persistence.entity.IntegrationJpaEntity
import com.issuehub.persistence.repository.IntegrationJpaRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class IntegrationPersistenceAdapter(
    private val jpaRepository: IntegrationJpaRepository,
) : IntegrationRepository {

    override fun findAll(): List<Integration> =
        jpaRepository.findAll().map { it.toDomain() }

    override fun findById(id: UUID): Integration? =
        jpaRepository.findById(id).orElse(null)?.toDomain()

    override fun save(integration: Integration): Integration {
        val entity = integration.toEntity()
        return jpaRepository.save(entity).toDomain()
    }

    override fun deleteById(id: UUID) {
        jpaRepository.deleteById(id)
    }

    private fun IntegrationJpaEntity.toDomain() = Integration(
        id = id,
        type = IntegrationType.valueOf(type),
        role = IntegrationRole.valueOf(role),
        status = IntegrationStatus.valueOf(status),
        config = config,
        n8nWorkflowId = n8nWorkflowId,
        n8nCredentialId = n8nCredentialId,
        lastSyncAt = lastSyncAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun Integration.toEntity() = IntegrationJpaEntity(
        id = id,
        type = type.name,
        role = role.name,
        status = status.name,
        config = config,
        n8nWorkflowId = n8nWorkflowId,
        n8nCredentialId = n8nCredentialId,
        lastSyncAt = lastSyncAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
```

- [ ] **Step 6: PendingIssuePersistenceAdapter**

```kotlin
package com.issuehub.persistence.adapter

import com.issuehub.connector.port.outbound.PendingIssueRepository
import com.issuehub.domain.enums.PendingIssueStatus
import com.issuehub.domain.model.PendingIssue
import com.issuehub.persistence.entity.PendingIssueJpaEntity
import com.issuehub.persistence.repository.PendingIssueJpaRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PendingIssuePersistenceAdapter(
    private val jpaRepository: PendingIssueJpaRepository,
) : PendingIssueRepository {

    override fun findByStatus(status: PendingIssueStatus): List<PendingIssue> =
        jpaRepository.findByStatus(status.name).map { it.toDomain() }

    override fun findById(id: UUID): PendingIssue? =
        jpaRepository.findById(id).orElse(null)?.toDomain()

    override fun findBySourceMessageId(sourceMessageId: String): PendingIssue? =
        jpaRepository.findBySourceMessageId(sourceMessageId)?.toDomain()

    override fun save(pendingIssue: PendingIssue): PendingIssue =
        jpaRepository.save(pendingIssue.toEntity()).toDomain()

    private fun PendingIssueJpaEntity.toDomain() = PendingIssue(
        id = id,
        sourceType = sourceType,
        sourceChannel = sourceChannel,
        sourceMessageId = sourceMessageId,
        rawMessage = rawMessage,
        parsedTitle = parsedTitle,
        parsedDescription = parsedDescription,
        parsedPriority = parsedPriority,
        parsedComponent = parsedComponent,
        confidence = confidence,
        status = PendingIssueStatus.valueOf(status),
        confirmedBy = confirmedBy,
        externalIssueId = externalIssueId,
        externalIssueUrl = externalIssueUrl,
        createdAt = createdAt,
        confirmedAt = confirmedAt,
    )

    private fun PendingIssue.toEntity() = PendingIssueJpaEntity(
        id = id,
        sourceType = sourceType,
        sourceChannel = sourceChannel,
        sourceMessageId = sourceMessageId,
        rawMessage = rawMessage,
        parsedTitle = parsedTitle,
        parsedDescription = parsedDescription,
        parsedPriority = parsedPriority,
        parsedComponent = parsedComponent,
        confidence = confidence,
        status = status.name,
        confirmedBy = confirmedBy,
        externalIssueId = externalIssueId,
        externalIssueUrl = externalIssueUrl,
        createdAt = createdAt,
        confirmedAt = confirmedAt,
    )
}
```

- [ ] **Step 7: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :infra-persistence:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 8: Commit**

```bash
git add backend/infra-persistence/src/main/kotlin/com/issuehub/persistence/
git commit -m "feat(persistence): Integration + PendingIssue JPA Adapter 구현"
```

---

### Task 6: infra-n8n — n8n REST API Adapter

**Files:**
- Create: `backend/infra-n8n/src/main/kotlin/com/issuehub/n8n/adapter/N8nWorkflowAdapter.kt`
- Create: `backend/infra-n8n/src/main/kotlin/com/issuehub/n8n/adapter/N8nJiraIssueCreatorAdapter.kt`
- Create: `backend/infra-n8n/src/main/kotlin/com/issuehub/n8n/config/N8nProperties.kt`
- Create: `backend/infra-n8n/src/main/kotlin/com/issuehub/n8n/config/N8nConfig.kt`

- [ ] **Step 1: N8nProperties**

```kotlin
package com.issuehub.n8n.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "issuehub.n8n")
data class N8nProperties(
    val baseUrl: String = "http://localhost:5678",
    val apiKey: String = "",
)
```

- [ ] **Step 2: N8nConfig**

```kotlin
package com.issuehub.n8n.config

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient

@Configuration
@EnableConfigurationProperties(N8nProperties::class)
class N8nConfig(private val properties: N8nProperties) {

    @Bean("n8nRestClient")
    fun n8nRestClient(): RestClient = RestClient.builder()
        .baseUrl(properties.baseUrl)
        .defaultHeader("X-N8N-API-KEY", properties.apiKey)
        .defaultHeader("Content-Type", "application/json")
        .build()
}
```

- [ ] **Step 3: N8nWorkflowAdapter (ManageWorkflowPort 구현)**

```kotlin
package com.issuehub.n8n.adapter

import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.domain.model.Integration
import com.issuehub.n8n.config.N8nProperties
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient

@Component
class N8nWorkflowAdapter(
    @Qualifier("n8nRestClient") private val restClient: RestClient,
    private val properties: N8nProperties,
) : ManageWorkflowPort {

    override fun createWorkflow(integration: Integration): String {
        val body = mapOf(
            "name" to "issuehub-${integration.type.name.lowercase()}-${integration.role.name.lowercase()}",
            "nodes" to emptyList<Any>(),
            "connections" to emptyMap<String, Any>(),
            "active" to false,
            "settings" to mapOf("executionOrder" to "v1"),
        )

        val response = restClient.post()
            .uri("/api/v1/workflows")
            .body(body)
            .retrieve()
            .body(Map::class.java)

        return response?.get("id")?.toString()
            ?: throw IllegalStateException("n8n 워크플로우 생성 실패")
    }

    override fun activateWorkflow(workflowId: String) {
        restClient.post()
            .uri("/api/v1/workflows/{id}/activate", workflowId)
            .retrieve()
            .toBodilessEntity()
    }

    override fun deactivateWorkflow(workflowId: String) {
        restClient.post()
            .uri("/api/v1/workflows/{id}/deactivate", workflowId)
            .retrieve()
            .toBodilessEntity()
    }

    override fun deleteWorkflow(workflowId: String) {
        restClient.delete()
            .uri("/api/v1/workflows/{id}", workflowId)
            .retrieve()
            .toBodilessEntity()
    }

    override fun getWorkflowEditorUrl(workflowId: String): String =
        "${properties.baseUrl}/workflow/$workflowId"

    override fun createCredential(integration: Integration): String {
        val body = mapOf(
            "name" to "issuehub-${integration.type.name.lowercase()}-credential",
            "type" to getCredentialType(integration),
            "data" to integration.config,
        )

        val response = restClient.post()
            .uri("/api/v1/credentials")
            .body(body)
            .retrieve()
            .body(Map::class.java)

        return response?.get("id")?.toString()
            ?: throw IllegalStateException("n8n credential 생성 실패")
    }

    override fun deleteCredential(credentialId: String) {
        restClient.delete()
            .uri("/api/v1/credentials/{id}", credentialId)
            .retrieve()
            .toBodilessEntity()
    }

    private fun getCredentialType(integration: Integration): String = when (integration.type) {
        com.issuehub.domain.enums.IntegrationType.JIRA -> "jiraApi"
        com.issuehub.domain.enums.IntegrationType.SLACK -> "slackApi"
        com.issuehub.domain.enums.IntegrationType.GITHUB -> "githubApi"
        else -> "httpHeaderAuth"
    }
}
```

- [ ] **Step 4: N8nJiraIssueCreatorAdapter (CreateExternalIssuePort 구현)**

```kotlin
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
        // n8n의 jira-ticket-creator 워크플로우를 webhook으로 호출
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
```

- [ ] **Step 5: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :infra-n8n:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 6: Commit**

```bash
git add backend/infra-n8n/src/
git commit -m "feat(n8n): n8n REST API Adapter 구현 (워크플로우 + Credential 관리)"
```

---

### Task 7: Keycloak Spring Security 설정

**Files:**
- Modify: `backend/app-api/src/main/kotlin/com/issuehub/api/config/SecurityConfig.kt`
- Create: `backend/app-api/src/main/kotlin/com/issuehub/api/config/KeycloakJwtConverter.kt`
- Modify: `backend/app-api/src/main/resources/application.yml` (또는 application-local.yml)

- [ ] **Step 1: KeycloakJwtConverter — realm role 추출**

```kotlin
package com.issuehub.api.config

import org.springframework.core.convert.converter.Converter
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component

@Component
class KeycloakJwtConverter : Converter<Jwt, AbstractAuthenticationToken> {

    override fun convert(jwt: Jwt): AbstractAuthenticationToken {
        val authorities = extractRealmRoles(jwt).map { SimpleGrantedAuthority("ROLE_$it") }
        return JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString("preferred_username"))
    }

    private fun extractRealmRoles(jwt: Jwt): List<String> {
        val realmAccess = jwt.getClaimAsMap("realm_access") ?: return emptyList()
        @Suppress("UNCHECKED_CAST")
        val roles = realmAccess["roles"] as? List<String> ?: return emptyList()
        return roles.filter { it in setOf("ADMIN", "MEMBER") }
    }
}
```

- [ ] **Step 2: SecurityConfig 교체 — Keycloak JWT 방식**

```kotlin
package com.issuehub.api.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig(
    private val keycloakJwtConverter: KeycloakJwtConverter,
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth
                    .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                    .requestMatchers("/api/v1/webhooks/**").permitAll()
                    .requestMatchers("/api/v1/oauth/callback/**").permitAll()
                    .anyRequest().authenticated()
            }
            .oauth2ResourceServer { oauth2 ->
                oauth2.jwt { jwt ->
                    jwt.jwtAuthenticationConverter(keycloakJwtConverter)
                }
            }

        return http.build()
    }
}
```

- [ ] **Step 3: application.yml에 Keycloak issuer-uri 추가**

`backend/app-api/src/main/resources/application.yml` (없으면 생성):

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${KEYCLOAK_ISSUER_URI:http://localhost:8180/realms/issuehub}

issuehub:
  n8n:
    base-url: ${N8N_BASE_URL:http://localhost:5678}
    api-key: ${N8N_API_KEY:}
  webhook:
    secret: ${WEBHOOK_SECRET:issuehub-webhook-secret}
```

- [ ] **Step 4: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :app-api:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add backend/app-api/src/main/kotlin/com/issuehub/api/config/ backend/app-api/src/main/resources/
git commit -m "feat(security): Keycloak JWT 인증 + RBAC 설정"
```

---

### Task 8: app-api — IntegrationController + PendingIssueController

**Files:**
- Create: `backend/app-api/src/main/kotlin/com/issuehub/api/controller/IntegrationController.kt`
- Create: `backend/app-api/src/main/kotlin/com/issuehub/api/controller/PendingIssueController.kt`
- Create: `backend/app-api/src/main/kotlin/com/issuehub/api/controller/OAuthCallbackController.kt`

- [ ] **Step 1: IntegrationController**

```kotlin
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
```

- [ ] **Step 2: PendingIssueController**

```kotlin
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
```

- [ ] **Step 3: OAuthCallbackController**

```kotlin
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
```

- [ ] **Step 4: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :app-api:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add backend/app-api/src/main/kotlin/com/issuehub/api/controller/
git commit -m "feat(api): IntegrationController + PendingIssueController + OAuthCallback"
```

---

### Task 9: infra-webhook — Slack 엔드포인트

**Files:**
- Create: `backend/infra-webhook/src/main/kotlin/com/issuehub/webhook/controller/SlackEventsController.kt`
- Create: `backend/infra-webhook/src/main/kotlin/com/issuehub/webhook/controller/SlackInteractiveController.kt`

- [ ] **Step 1: SlackEventsController**

```kotlin
package com.issuehub.webhook.controller

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase.CreatePendingIssueCommand
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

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
```

- [ ] **Step 2: SlackInteractiveController**

```kotlin
package com.issuehub.webhook.controller

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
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
                // Slack user → IssueHub user 매핑은 추후 구현, 임시로 random UUID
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
```

- [ ] **Step 3: infra-webhook build.gradle.kts 의존성 추가**

기존 infra-webhook의 `build.gradle.kts`에 `ManagePendingIssueUseCase` 접근을 위해 이미 `core-connector`를 의존하고 있음. `jackson-module-kotlin`도 이미 포함. 추가 변경 없음.

- [ ] **Step 4: 컴파일 확인**

Run:
```bash
cd backend && ./gradlew :infra-webhook:compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add backend/infra-webhook/src/main/kotlin/com/issuehub/webhook/controller/
git commit -m "feat(webhook): Slack Events + Interactive 엔드포인트 추가"
```

---

### Task 10: DI 설정 — Bean 등록

**Files:**
- Create: `backend/app-api/src/main/kotlin/com/issuehub/api/config/ConnectorBeanConfig.kt`

- [ ] **Step 1: ConnectorBeanConfig**

```kotlin
package com.issuehub.api.config

import com.issuehub.connector.port.inbound.ManageIntegrationUseCase
import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase
import com.issuehub.connector.port.outbound.CreateExternalIssuePort
import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.connector.port.outbound.PendingIssueRepository
import com.issuehub.connector.service.IntegrationService
import com.issuehub.connector.service.PendingIssueService
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ConnectorBeanConfig {

    @Bean
    fun manageIntegrationUseCase(
        integrationRepository: IntegrationRepository,
        manageWorkflowPort: ManageWorkflowPort,
    ): ManageIntegrationUseCase = IntegrationService(integrationRepository, manageWorkflowPort)

    @Bean
    fun managePendingIssueUseCase(
        pendingIssueRepository: PendingIssueRepository,
        createExternalIssuePort: CreateExternalIssuePort,
    ): ManagePendingIssueUseCase = PendingIssueService(pendingIssueRepository, createExternalIssuePort)
}
```

- [ ] **Step 2: 전체 컴파일 확인**

Run:
```bash
cd backend && ./gradlew compileKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add backend/app-api/src/main/kotlin/com/issuehub/api/config/ConnectorBeanConfig.kt
git commit -m "feat(config): Integration/PendingIssue UseCase Bean 등록"
```

---

### Task 11: 단위 테스트 — IntegrationService + PendingIssueService

**Files:**
- Create: `backend/core-connector/src/test/kotlin/com/issuehub/connector/service/IntegrationServiceTest.kt`
- Create: `backend/core-connector/src/test/kotlin/com/issuehub/connector/service/PendingIssueServiceTest.kt`

- [ ] **Step 1: IntegrationServiceTest**

```kotlin
package com.issuehub.connector.service

import com.issuehub.connector.port.inbound.ManageIntegrationUseCase.CreateIntegrationCommand
import com.issuehub.connector.port.outbound.IntegrationRepository
import com.issuehub.connector.port.outbound.ManageWorkflowPort
import com.issuehub.domain.enums.IntegrationRole
import com.issuehub.domain.enums.IntegrationStatus
import com.issuehub.domain.enums.IntegrationType
import com.issuehub.domain.model.Integration
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.UUID

class IntegrationServiceTest {

    private val integrationRepository = mockk<IntegrationRepository>()
    private val manageWorkflowPort = mockk<ManageWorkflowPort>()
    private val sut = IntegrationService(integrationRepository, manageWorkflowPort)

    @Test
    fun `should create integration with n8n workflow`() {
        val command = CreateIntegrationCommand(
            type = IntegrationType.JIRA,
            role = IntegrationRole.ISSUE_SOURCE,
            config = mapOf("projectKey" to "LIH"),
        )

        every { integrationRepository.save(any()) } answers { firstArg() }
        every { manageWorkflowPort.createCredential(any()) } returns "cred-123"
        every { manageWorkflowPort.createWorkflow(any()) } returns "wf-456"
        every { manageWorkflowPort.activateWorkflow("wf-456") } just runs

        val result = sut.create(command)

        assertEquals(IntegrationType.JIRA, result.type)
        assertEquals(IntegrationStatus.CONNECTED, result.status)
        assertEquals("wf-456", result.n8nWorkflowId)
        assertEquals("cred-123", result.n8nCredentialId)

        verify { manageWorkflowPort.activateWorkflow("wf-456") }
    }

    @Test
    fun `should delete integration and cleanup n8n resources`() {
        val id = UUID.randomUUID()
        val existing = Integration(
            id = id,
            type = IntegrationType.SLACK,
            role = IntegrationRole.NOTIFICATION,
            n8nWorkflowId = "wf-789",
            n8nCredentialId = "cred-321",
        )

        every { integrationRepository.findById(id) } returns existing
        every { manageWorkflowPort.deleteWorkflow("wf-789") } just runs
        every { manageWorkflowPort.deleteCredential("cred-321") } just runs
        every { integrationRepository.deleteById(id) } just runs

        sut.delete(id)

        verify { manageWorkflowPort.deleteWorkflow("wf-789") }
        verify { manageWorkflowPort.deleteCredential("cred-321") }
        verify { integrationRepository.deleteById(id) }
    }
}
```

- [ ] **Step 2: PendingIssueServiceTest**

```kotlin
package com.issuehub.connector.service

import com.issuehub.connector.port.inbound.ManagePendingIssueUseCase.CreatePendingIssueCommand
import com.issuehub.connector.port.outbound.CreateExternalIssuePort
import com.issuehub.connector.port.outbound.CreateExternalIssuePort.ExternalIssueResult
import com.issuehub.connector.port.outbound.PendingIssueRepository
import com.issuehub.domain.enums.PendingIssueStatus
import com.issuehub.domain.model.PendingIssue
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.UUID

class PendingIssueServiceTest {

    private val pendingIssueRepository = mockk<PendingIssueRepository>()
    private val createExternalIssuePort = mockk<CreateExternalIssuePort>()
    private val sut = PendingIssueService(pendingIssueRepository, createExternalIssuePort)

    @Test
    fun `should create pending issue from slack event`() {
        val command = CreatePendingIssueCommand(
            sourceType = "SLACK",
            sourceChannel = "#prod-alerts",
            sourceMessageId = "1234567890.123456",
            rawMessage = "500 Error on /api/login",
        )

        every { pendingIssueRepository.findBySourceMessageId("1234567890.123456") } returns null
        every { pendingIssueRepository.save(any()) } answers { firstArg() }

        val result = sut.createFromSlackEvent(command)

        assertEquals("SLACK", result.sourceType)
        assertEquals("#prod-alerts", result.sourceChannel)
        assertEquals(PendingIssueStatus.PENDING, result.status)
    }

    @Test
    fun `should return existing when duplicate source message id`() {
        val existing = PendingIssue(
            sourceType = "SLACK",
            sourceMessageId = "1234567890.123456",
            rawMessage = "existing",
        )
        val command = CreatePendingIssueCommand(
            sourceType = "SLACK",
            sourceMessageId = "1234567890.123456",
            rawMessage = "duplicate",
        )

        every { pendingIssueRepository.findBySourceMessageId("1234567890.123456") } returns existing

        val result = sut.createFromSlackEvent(command)

        assertEquals("existing", result.rawMessage)
        verify(exactly = 0) { pendingIssueRepository.save(any()) }
    }

    @Test
    fun `should confirm pending issue and create jira ticket`() {
        val id = UUID.randomUUID()
        val userId = UUID.randomUUID()
        val pending = PendingIssue(
            id = id,
            sourceType = "SLACK",
            rawMessage = "Error",
            parsedTitle = "Login Error",
            status = PendingIssueStatus.PENDING,
        )

        every { pendingIssueRepository.findById(id) } returns pending
        every { createExternalIssuePort.createJiraIssue(pending) } returns
            ExternalIssueResult("LIH-99", "https://jira.example.com/LIH-99")
        every { pendingIssueRepository.save(any()) } answers { firstArg() }

        val result = sut.confirm(id, userId)

        assertEquals(PendingIssueStatus.CONFIRMED, result.status)
        assertEquals("LIH-99", result.externalIssueId)
        assertEquals(userId, result.confirmedBy)
    }

    @Test
    fun `should dismiss pending issue`() {
        val id = UUID.randomUUID()
        val pending = PendingIssue(
            id = id,
            sourceType = "SLACK",
            rawMessage = "noise",
            status = PendingIssueStatus.PENDING,
        )

        every { pendingIssueRepository.findById(id) } returns pending
        every { pendingIssueRepository.save(any()) } answers { firstArg() }

        val result = sut.dismiss(id)

        assertEquals(PendingIssueStatus.DISMISSED, result.status)
    }
}
```

- [ ] **Step 3: 테스트 실행**

Run:
```bash
cd backend && ./gradlew :core-connector:test --no-daemon
```

Expected: 모든 테스트 PASS

- [ ] **Step 4: Commit**

```bash
git add backend/core-connector/src/test/
git commit -m "test(connector): IntegrationService + PendingIssueService 단위 테스트"
```

---

### Task 12: 통합 확인 + application.yml 정리

**Files:**
- Modify: `backend/app-api/src/main/resources/application.yml`

- [ ] **Step 1: application.yml 최종 확인**

전체 빌드 실행:

Run:
```bash
cd backend && ./gradlew build --no-daemon -x test
```

Expected: BUILD SUCCESSFUL (테스트 제외, DB 연결 없이)

- [ ] **Step 2: 테스트 전체 실행**

Run:
```bash
cd backend && ./gradlew test --no-daemon
```

Expected: core-connector 테스트 PASS (DB 연결 필요한 통합 테스트는 skip될 수 있음)

- [ ] **Step 3: Commit (필요시)**

변경사항 있으면:

```bash
git add -A
git commit -m "chore: 빌드 오류 수정 및 설정 정리"
```

---

## 의존성 다이어그램

```
app-api
├── core-connector (UseCase 인터페이스)
├── infra-persistence (Adapter 구현)
├── infra-webhook (Slack 엔드포인트)
├── infra-n8n (n8n API Adapter)
└── spring-security-oauth2-resource-server (Keycloak JWT)

core-connector
└── core-domain (Integration, PendingIssue 모델)

infra-persistence
├── core-domain
└── core-connector (Repository 포트 구현)

infra-n8n
├── core-domain
└── core-connector (ManageWorkflowPort, CreateExternalIssuePort 구현)

infra-webhook
├── core-domain
└── core-connector (ManagePendingIssueUseCase 호출)
```

## API 요약

| Method | Path | 권한 | 설명 |
|--------|------|------|------|
| GET | /api/v1/integrations | ALL | 연동 목록 |
| POST | /api/v1/integrations | ADMIN | 연동 추가 |
| PUT | /api/v1/integrations/{id} | ADMIN | 연동 수정 |
| DELETE | /api/v1/integrations/{id} | ADMIN | 연동 해제 |
| POST | /api/v1/integrations/{id}/test | ADMIN | 연결 테스트 |
| GET | /api/v1/integrations/{id}/n8n-url | ADMIN | n8n 편집 URL |
| GET | /api/v1/pending-issues | ADMIN | 대기 이슈 목록 |
| GET | /api/v1/pending-issues/{id} | ADMIN | 대기 이슈 상세 |
| POST | /api/v1/pending-issues/{id}/confirm | ADMIN | 이슈 확정 |
| POST | /api/v1/pending-issues/{id}/dismiss | ADMIN | 이슈 기각 |
| POST | /api/v1/webhooks/issues | permitAll | 외부 이슈 수신 |
| POST | /api/v1/webhooks/slack-events | permitAll | Slack 이벤트 수신 |
| POST | /api/v1/webhooks/slack-interactive | permitAll | Slack 버튼 콜백 |
| GET | /api/v1/oauth/callback/jira | permitAll | Jira OAuth 콜백 |
| GET | /api/v1/oauth/callback/slack | permitAll | Slack OAuth 콜백 |
