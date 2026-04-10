package com.perkchat.sentinel;

import org.springframework.ai.vectorstore.chroma.autoconfigure.ChromaVectorStoreAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * PerkChat Sentinel — Entry Point
 *
 * <p>Hybrid RAG-powered chat engine for HR and organizational knowledge retrieval.
 * Combines vector search (ChromaDB) with intent-based relational lookups (PostgreSQL)
 * to deliver accurate, context-aware answers via Ollama (Llama 3.2).
 *
 * <p>Architecture:
 * <ul>
 *   <li>Module B (Ingestion): FileIngestionService watches tenant directories.</li>
 *   <li>Module C (Chat):      ChatService orchestrates hybrid retrieval + LLM inference.</li>
 *   <li>Module D (Security):  JWT-authenticated REST API with full audit logging.</li>
 * </ul>
 */
@SpringBootApplication(exclude = { ChromaVectorStoreAutoConfiguration.class })
@EnableAsync
@EnableScheduling
public class SentinelApplication {

    public static void main(String[] args) {
        SpringApplication.run(SentinelApplication.class, args);
    }
}
