package com.mira.mira_backend.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class MemoryTimeline {
    public enum Kind {
        PROFILE_EDITED, PREFERENCE_LEARNED, DISCOVERY_ACCEPTED
    }

    public record Event(Kind kind, Instant occurredAt) {
    }

    private final JdbcClient jdbc;

    public MemoryTimeline(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void record(UUID userId, Kind kind) {
        jdbc.sql("INSERT INTO memory_activity_event (user_id, kind) VALUES (?, ?)")
                .params(userId, kind.name())
                .update();
    }

    void purge(UUID userId) {
        jdbc.sql("DELETE FROM memory_activity_event WHERE user_id = ?")
                .param(userId)
                .update();
    }

    public List<Event> recent(UUID userId) {
        return jdbc.sql("""
                SELECT kind, occurred_at FROM memory_activity_event
                WHERE user_id = ?
                ORDER BY occurred_at DESC, id DESC LIMIT 20
                """)
                .param(userId)
                .query((row, index) -> new Event(
                        Kind.valueOf(row.getString("kind")),
                        row.getObject("occurred_at", OffsetDateTime.class).toInstant()))
                .list();
    }
}
