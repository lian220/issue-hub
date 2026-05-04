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
    fun `should create pending issue when slack event received`() {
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
            sourceChannel = "#prod-alerts",
            sourceMessageId = "1234567890.123456",
            rawMessage = "existing",
        )
        val command = CreatePendingIssueCommand(
            sourceType = "SLACK",
            sourceChannel = "#prod-alerts",
            sourceMessageId = "1234567890.123456",
            rawMessage = "duplicate",
        )

        every { pendingIssueRepository.findBySourceMessageId("1234567890.123456") } returns existing

        val result = sut.createFromSlackEvent(command)

        assertEquals("existing", result.rawMessage)
        verify(exactly = 0) { pendingIssueRepository.save(any()) }
    }

    @Test
    fun `should confirm pending issue and create jira ticket when pending`() {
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
    fun `should dismiss pending issue when pending`() {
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
