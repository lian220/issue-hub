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
