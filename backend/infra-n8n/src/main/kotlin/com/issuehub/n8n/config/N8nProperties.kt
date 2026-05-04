package com.issuehub.n8n.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "issuehub.n8n")
data class N8nProperties(
    val baseUrl: String = "http://localhost:5678",
    val apiKey: String = "",
)
