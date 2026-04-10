package com.perkchat.sentinel.ingestion;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.dsl.Pollers;
import org.springframework.integration.file.FileReadingMessageSource;
import org.springframework.integration.file.RecursiveDirectoryScanner;
import org.springframework.integration.file.filters.AcceptOnceFileListFilter;
import org.springframework.integration.file.filters.CompositeFileListFilter;
import org.springframework.integration.file.filters.SimplePatternFileListFilter;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Module B: Document Ingestion Service
 *
 * <p>Uses Spring Integration's {@link FileReadingMessageSource} to watch the tenant storage
 * root directory. When a new file appears in a tenant sub-directory, it is parsed by Apache Tika,
 * split into chunks by {@link TokenTextSplitter}, and stored in ChromaDB with tenant metadata.
 *
 * <p>The {@code AcceptOnceFileListFilter} prevents reprocessing files across restarts.
 * File format support: PDF, DOCX, XLSX, TXT, HTML, and all formats Tika supports.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class FileIngestionService {

    private final VectorStore         vectorStore;
    private final IngestionLogService ingestionLog;

    @Value("${sentinel.ingestion.watch-root}")
    private String watchRoot;

    @Value("${sentinel.ingestion.polling-interval-ms}")
    private long pollingIntervalMs;

    @PostConstruct
    void ensureWatchRootExists() {
        try {
            Files.createDirectories(Paths.get(watchRoot));
            log.info("[INGESTION] Watching for tenant documents under: {}", watchRoot);
        } catch (Exception e) {
            log.error("[INGESTION] Could not create watch root: {}", watchRoot, e);
        }
    }

    /**
     * Spring Integration flow: polls the watch root for new files,
     * then dispatches each file to the ingestion pipeline.
     */
    @Bean
    public IntegrationFlow documentIngestionFlow() {
        return IntegrationFlow
                .from(tenantFileSource(),
                        // FIX: Use Duration instead of TimeUnit
                        c -> c.poller(Pollers.fixedDelay(Duration.ofMillis(pollingIntervalMs))))
                  .handle(File.class, (file, headers) -> {
                      ingestFile(file);
                      return null;
                  })
                  .get();
    }

    @Bean
    public FileReadingMessageSource tenantFileSource() {
        // Composite filter: only process each file once + only valid document types.
        // IMPORTANT: When using an external DirectoryScanner, filters MUST be set on
        // the scanner — NOT on the FileReadingMessageSource (throws IllegalStateException).
        var compositeFilter = new CompositeFileListFilter<>(List.of(
                new AcceptOnceFileListFilter<>(),
                new SimplePatternFileListFilter("*.{pdf,docx,doc,xlsx,xls,txt,html,pptx}")
        ));

        RecursiveDirectoryScanner scanner = new RecursiveDirectoryScanner();
        scanner.setFilter(compositeFilter);  // ← filter on the scanner, not the source

        FileReadingMessageSource source = new FileReadingMessageSource();
        source.setDirectory(new File(watchRoot));
        source.setScanner(scanner);          // ← scanner is set last
        return source;
    }

    /**
     * Core ingestion pipeline for a single file.
     * Extract tenant_id from the parent directory name (the directory IS the tenant ID).
     */
    private void ingestFile(File file) {
        String tenantDirName = file.getParentFile().getName();
        UUID   tenantId;

        try {
            tenantId = UUID.fromString(tenantDirName);
        } catch (IllegalArgumentException e) {
            log.warn("[INGESTION] Skipping file in non-UUID directory: {}", file.getAbsolutePath());
            return;
        }

        String fileChecksum = computeChecksum(file);

        // Skip if already ingested (idempotency)
        if (ingestionLog.isAlreadyProcessed(tenantId, fileChecksum)) {
            log.debug("[INGESTION] Already processed, skipping: {}", file.getName());
            return;
        }

        log.info("[INGESTION] Processing: tenant={} file={}", tenantId, file.getName());

        try {
            // 1. EXTRACT — Tika parses the document
            var reader    = new TikaDocumentReader(file.toURI().toString());
            List<Document> rawDocs = reader.get();

            // 2. TRANSFORM — Split into token-bounded chunks
            var splitter  = new TokenTextSplitter(800, 100, 10, 5000, true);
            List<Document> chunks = splitter.apply(rawDocs);

            // 3. ENRICH — Tag every chunk with tenant metadata for filtering
            List<Document> enriched = chunks.stream().map(chunk -> {
                Map<String, Object> meta = new HashMap<>(chunk.getMetadata());
                meta.put("tenant_id",  tenantId.toString());
                meta.put("source",     file.getName());
                meta.put("ingested_at", java.time.Instant.now().toString());
                return new Document(chunk.getText(), meta);
            }).toList();

            // 4. LOAD — Store in ChromaDB
            vectorStore.add(enriched);

            // 5. Record in the audit log
            ingestionLog.markProcessed(tenantId, file.getAbsolutePath(), fileChecksum);
            log.info("[INGESTION] Stored {} chunks for tenant={} file={}", enriched.size(), tenantId, file.getName());

        } catch (Exception e) {
            ingestionLog.markFailed(tenantId, file.getAbsolutePath(), fileChecksum, e.getMessage());
            log.error("[INGESTION] Failed to ingest file: {} — {}", file.getName(), e.getMessage(), e);
        }
    }

    private String computeChecksum(File file) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            digest.update(Files.readAllBytes(file.toPath()));
            return HexFormat.of().formatHex(digest.digest());
        } catch (Exception e) {
            return file.getName() + "_" + file.length();
        }
    }
}
