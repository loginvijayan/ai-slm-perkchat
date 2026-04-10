package com.perkchat.sentinel.domain.repository;

import com.perkchat.sentinel.domain.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    Page<Conversation> findByTenantIdAndSessionIdOrderByTimestampAsc(
            UUID tenantId, String sessionId, Pageable pageable);

    /** Retrieves the most recent conversation turn for a session — used to build the hash chain. */
    @Query("SELECT c FROM Conversation c WHERE c.tenant.id = :tenantId AND c.sessionId = :sessionId " +
           "ORDER BY c.timestamp DESC LIMIT 1")
    Optional<Conversation> findLatestByTenantAndSession(
            @Param("tenantId") UUID tenantId,
            @Param("sessionId") String sessionId);

    long countByTenantIdAndSessionId(UUID tenantId, String sessionId);
}
