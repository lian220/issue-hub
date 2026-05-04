package com.issuehub.persistence.repository

import com.issuehub.persistence.entity.IntegrationJpaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface IntegrationJpaRepository : JpaRepository<IntegrationJpaEntity, UUID>
