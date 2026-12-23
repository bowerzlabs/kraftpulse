-- RENAME THIS FILE to the next Flyway version after your latest migration, for example
-- V4__resource_usage.sql. Flyway ignores it until it starts with V<number>__.

-- ---------------------------------------------------------------------------
-- Per-request resource usage. Nullable: rows written before this migration have no data,
-- and some values are unavailable on some JVMs (virtual threads, no thread allocation counters).
-- ---------------------------------------------------------------------------
ALTER TABLE kp_inbound_http_request_events ADD COLUMN thread_allocated_bytes INTEGER; -- bytes allocated on the request thread
ALTER TABLE kp_inbound_http_request_events ADD COLUMN thread_cpu_time_ns     INTEGER; -- CPU time used by the request thread
ALTER TABLE kp_inbound_http_request_events ADD COLUMN heap_used_bytes        INTEGER; -- JVM heap in use at the end of the request (shared context)
ALTER TABLE kp_inbound_http_request_events ADD COLUMN gc_count               INTEGER; -- GC pauses that overlapped the request
ALTER TABLE kp_inbound_http_request_events ADD COLUMN gc_time_ms             INTEGER; -- total GC pause time that overlapped the request

-- Heaviest requests first
CREATE INDEX IF NOT EXISTS idx_kp_inbound_http_allocated
    ON kp_inbound_http_request_events (thread_allocated_bytes DESC);

-- ---------------------------------------------------------------------------
-- JVM-wide samples, one row per sampling interval. The JVM is one process shared by all modules,
-- so only the default store is written to; the table also exists, empty, in module stores.
-- GC columns are cumulative since JVM start: subtract two rows to get a rate.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS kp_jvm_samples (
                                              id                    INTEGER PRIMARY KEY AUTOINCREMENT,
                                              timestamp             TEXT    NOT NULL,   -- yyyy-MM-ddTHH:mm:ss.SSSZ (UTC, fixed width so it sorts)
                                              heap_used_bytes       INTEGER NOT NULL,
                                              heap_committed_bytes  INTEGER NOT NULL,
                                              heap_max_bytes        INTEGER NOT NULL,
                                              non_heap_used_bytes   INTEGER NOT NULL,
                                              gc_count              INTEGER NOT NULL,
                                              gc_time_ms            INTEGER NOT NULL,
                                              threads_live          INTEGER NOT NULL,
                                              threads_peak          INTEGER NOT NULL,
                                              process_cpu           REAL,               -- 0..1
                                              system_cpu            REAL,               -- 0..1
                                              open_files            INTEGER,
                                              classes_loaded        INTEGER,
                                              rss_bytes             INTEGER             -- /proc VmRSS; Linux only
);

CREATE INDEX IF NOT EXISTS idx_kp_jvm_samples_timestamp
    ON kp_jvm_samples (timestamp);