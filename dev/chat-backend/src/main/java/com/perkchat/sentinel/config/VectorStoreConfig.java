package com.perkchat.sentinel.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.chroma.vectorstore.ChromaVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Custom configuration for Chroma VectorStore.
 *
 * NOTE: We deliberately build a fresh RestClient.Builder backed by
 * SimpleClientHttpRequestFactory instead of using the auto-configured
 * RestClient.Builder. Spring Boot 3's default builder uses JDK's HttpClient
 * (JDK 11+) which has its own IPv6 resolution and ignores
 * -Djava.net.preferIPv4Stack=true. SimpleClientHttpRequestFactory uses
 * classic Java sockets and correctly resolves localhost → 127.0.0.1 on macOS.
 */
@Configuration
@Slf4j
public class VectorStoreConfig {

    @Value("${spring.ai.vectorstore.chroma.client.host:localhost}")
    private String host;

    @Value("${spring.ai.vectorstore.chroma.client.port:8000}")
    private int port;

    // ChromaDB on macOS often binds only to ::1 (IPv6 loopback).
    // Force use of IPv6 literal to bypass Java's preference for IPv4 (127.0.0.1).
    // Curl confirms: localhost:8000 → [::1] ✅   127.0.0.1:8000 → hangs ❌
    private static final String CHROMA_BASE_URL = "http://[::1]:8000";

    @Value("${spring.ai.vectorstore.chroma.tenant:default_tenant}")
    private String tenant;

    @Value("${spring.ai.vectorstore.chroma.database:default_database}")
    private String database;

    @Value("${spring.ai.vectorstore.chroma.collection-name:perkchat_default}")
    private String collectionName;

    @Value("${spring.ai.vectorstore.chroma.initialize-schema:true}")
    private boolean initializeSchema;

    @Bean
    public ChromaApi chromaApi(ObjectMapper objectMapper) {
        // Bypass DNS resolution entirely — use IPv6 literal [::1] which is where
        // ChromaDB actually listens. Java's HttpURLConnection resolves this correctly.
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(30_000);

        RestClient.Builder builder = RestClient.builder().requestFactory(requestFactory);

        log.info("[CHROMA] Connecting to ChromaDB at: {}", CHROMA_BASE_URL);
        return new ChromaApi(CHROMA_BASE_URL, builder, objectMapper);
    }


    @Bean
    @Primary
    public VectorStore vectorStore(ChromaApi chromaApi, EmbeddingModel embeddingModel) {
        log.info("[CHROMA] Initializing ChromaVectorStore: tenant={}, db={}, collection={}", 
                 tenant, database, collectionName);
        
        return ChromaVectorStore.builder(chromaApi, embeddingModel)
                .tenantName(tenant)
                .databaseName(database)
                .collectionName(collectionName)
                .initializeSchema(initializeSchema)
                .build();
    }
}
