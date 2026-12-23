package com.bowerzlabs.kraftpulse.sqlite.storage;

import com.bowerzlabs.kraftpulse.shared.model.JvmBucket;
import com.bowerzlabs.kraftpulse.shared.model.JvmSample;
import com.bowerzlabs.kraftpulse.shared.store.JvmSampleRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Plain-JDBC storage for JVM samples. It sits beside the Exposed-based event store and only needs
 * a DataSource on the same SQLite file, so the event store's internals stay untouched.
 */
public final class SqliteJvmSampleRepository implements JvmSampleRepository {

    /** Fixed width, so string comparison in SQL orders timestamps correctly. */
    private static final DateTimeFormatter TS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private static final String INSERT = """
            INSERT INTO kp_jvm_samples (
                timestamp, heap_used_bytes, heap_committed_bytes, heap_max_bytes, non_heap_used_bytes,
                gc_count, gc_time_ms, threads_live, threads_peak, process_cpu, system_cpu,
                open_files, classes_loaded, rss_bytes)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String BUCKETS = """
            SELECT (CAST(strftime('%s', timestamp) AS INTEGER) / ?) * ? AS bucket,
                   AVG(heap_used_bytes), MAX(heap_used_bytes), MAX(heap_committed_bytes), MAX(heap_max_bytes),
                   MAX(rss_bytes), AVG(process_cpu), AVG(system_cpu), MAX(threads_live),
                   MAX(gc_count) - MIN(gc_count), MAX(gc_time_ms) - MIN(gc_time_ms)
            FROM kp_jvm_samples
            WHERE timestamp >= ? AND timestamp <= ?
            GROUP BY bucket
            ORDER BY bucket
            """;

    private final DataSource dataSource;

    public SqliteJvmSampleRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void save(JvmSample s) {
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(INSERT)) {
            ps.setString(1, TS.format(s.timestamp()));
            ps.setLong(2, s.heapUsedBytes());
            ps.setLong(3, s.heapCommittedBytes());
            ps.setLong(4, s.heapMaxBytes());
            ps.setLong(5, s.nonHeapUsedBytes());
            ps.setLong(6, s.gcCount());
            ps.setLong(7, s.gcTimeMs());
            ps.setInt(8, s.threadsLive());
            ps.setInt(9, s.threadsPeak());
            setDouble(ps, 10, s.processCpu());
            setDouble(ps, 11, s.systemCpu());
            setLong(ps, 12, s.openFiles());
            setLong(ps, 13, s.classesLoaded());
            setLong(ps, 14, s.rssBytes());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Could not save JVM sample", e);
        }
    }

    @Override
    public List<JvmBucket> buckets(Instant from, Instant to, int bucketSeconds) {
        int size = Math.max(1, bucketSeconds);
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(BUCKETS)) {
            ps.setInt(1, size);
            ps.setInt(2, size);
            ps.setString(3, TS.format(from));
            ps.setString(4, TS.format(to));
            try (ResultSet rs = ps.executeQuery()) {
                List<JvmBucket> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(new JvmBucket(
                            Instant.ofEpochSecond(rs.getLong(1)),
                            (long) rs.getDouble(2),
                            rs.getLong(3),
                            rs.getLong(4),
                            rs.getLong(5),
                            nullableLong(rs, 6),
                            nullableDouble(rs, 7),
                            nullableDouble(rs, 8),
                            rs.getInt(9),
                            Math.max(0, rs.getLong(10)),
                            Math.max(0, rs.getLong(11))));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read JVM samples", e);
        }
    }

    @Override
    public int deleteOlderThan(Instant cutoff) {
        try (Connection c = open();
             PreparedStatement ps = c.prepareStatement("DELETE FROM kp_jvm_samples WHERE timestamp < ?")) {
            ps.setString(1, TS.format(cutoff));
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Could not prune JVM samples", e);
        }
    }

    /** The event store writes to the same file, so wait briefly for its lock instead of failing. */
    private Connection open() throws SQLException {
        Connection c = dataSource.getConnection();
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA busy_timeout = 3000");
        } catch (SQLException e) {
            c.close();
            throw e;
        }
        return c;
    }

    private static void setLong(PreparedStatement ps, int i, Long v) throws SQLException {
        if (v == null) {
            ps.setNull(i, Types.INTEGER);
        } else {
            ps.setLong(i, v);
        }
    }

    private static void setDouble(PreparedStatement ps, int i, Double v) throws SQLException {
        if (v == null) {
            ps.setNull(i, Types.REAL);
        } else {
            ps.setDouble(i, v);
        }
    }

    private static Long nullableLong(ResultSet rs, int i) throws SQLException {
        long v = rs.getLong(i);
        return rs.wasNull() ? null : v;
    }

    private static Double nullableDouble(ResultSet rs, int i) throws SQLException {
        double v = rs.getDouble(i);
        return rs.wasNull() ? null : v;
    }
}