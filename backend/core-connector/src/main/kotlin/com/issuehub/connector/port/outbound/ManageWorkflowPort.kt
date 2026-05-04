package com.issuehub.connector.port.outbound

import com.issuehub.domain.model.Integration

interface ManageWorkflowPort {
    fun createWorkflow(integration: Integration): String
    fun activateWorkflow(workflowId: String)
    fun deactivateWorkflow(workflowId: String)
    fun deleteWorkflow(workflowId: String)
    fun getWorkflowEditorUrl(workflowId: String): String
    fun createCredential(integration: Integration): String
    fun deleteCredential(credentialId: String)
}
