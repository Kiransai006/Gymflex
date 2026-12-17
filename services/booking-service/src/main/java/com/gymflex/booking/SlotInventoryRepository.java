package com.gymflex.booking;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Plain SQL on purpose: capacity is enforced by one atomic conditional UPDATE, never read-then-write. */
@Repository
class SlotInventoryRepository {
    private final JdbcClient jdbc;

    SlotInventoryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return false when the slot is full. Must run inside a transaction. */
    boolean reserve(UUID gym, Instant slot, int capacity) {
        jdbc.sql("""
                INSERT INTO slot_inventory (gym_id, slot_start, capacity, reserved)
                VALUES (:gym, :slot, :capacity, 0) ON CONFLICT DO NOTHING""")
                .param("gym", gym).param("slot", Timestamp.from(slot)).param("capacity", capacity).update();
        // PostgreSQL row-locks and re-checks the WHERE clause, so concurrent callers queue up here.
        return jdbc.sql("""
                UPDATE slot_inventory SET capacity = GREATEST(:capacity, reserved + 1), reserved = reserved + 1
                WHERE gym_id = :gym AND slot_start = :slot AND reserved < :capacity""")
                .param("gym", gym).param("slot", Timestamp.from(slot)).param("capacity", capacity).update() == 1;
    }

    void release(UUID gym, Instant start, int hours) {
        for (int i = 0; i < hours; i++) {
            jdbc.sql("""
                    UPDATE slot_inventory SET reserved = reserved - 1
                    WHERE gym_id = :gym AND slot_start = :slot AND reserved > 0""")
                    .param("gym", gym).param("slot", Timestamp.from(start.plusSeconds(3600L * i))).update();
        }
    }

    Map<Instant, Integer> reserved(UUID gym, Instant from, Instant to) {
        record Row(Instant slot, int reserved) {}
        List<Row> rows = jdbc.sql("""
                SELECT slot_start, reserved FROM slot_inventory
                WHERE gym_id = :gym AND slot_start >= :from AND slot_start < :to""")
                .param("gym", gym).param("from", Timestamp.from(from)).param("to", Timestamp.from(to))
                .query((rs, n) -> new Row(rs.getTimestamp(1).toInstant(), rs.getInt(2))).list();
        Map<Instant, Integer> result = new HashMap<>();
        rows.forEach(r -> result.put(r.slot(), r.reserved()));
        return result;
    }
}
