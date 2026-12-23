package com.bowerzlabs.kraftpulse.sniffer.jdbc;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationQueryEvent;
import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Module: sql-sniffer */
public class JdbcQueryEventMapper {

    private static final Pattern STRING_LITERAL = Pattern.compile("'(?:[^']|'')*'");
    private static final Pattern NUMBER_LITERAL =
            Pattern.compile("(?<=[=<>!\\s(,])-?\\d+(?:\\.\\d+)?(?=[\\s),;]|$)");
    private static final Pattern IN_LIST =
            Pattern.compile("(?i)\\bin\\s*\\(\\s*\\?(?:\\s*,\\s*\\?)*\\s*\\)");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    public record TraceContextInfo(String traceId, String spanId, String parentSpanId, String requestId) {
    }

    private final String applicationName;
    private final LongSupplier slowQueryThresholdMs;
    private final Supplier<TraceContextInfo> traceContextSupplier;
    /** Thread-local repository call, may return null. */
    private final Supplier<QueryRepositoryInfo> repositoryContextSupplier;
    private final Supplier<DatabaseInfo> databaseInfoSupplier;
    private final Supplier<String> transactionSupplier;
    private final com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector nPlusOneDetector;

    public JdbcQueryEventMapper(
            String applicationName,
            LongSupplier slowQueryThresholdMs,
            Supplier<TraceContextInfo> traceContextSupplier,
            Supplier<QueryRepositoryInfo> repositoryContextSupplier,
            Supplier<DatabaseInfo> databaseInfoSupplier,
            Supplier<String> transactionSupplier,
            com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector nPlusOneDetector
    ) {
        this.applicationName = applicationName;
        this.slowQueryThresholdMs = slowQueryThresholdMs;
        this.traceContextSupplier = traceContextSupplier;
        this.repositoryContextSupplier = repositoryContextSupplier;
        this.databaseInfoSupplier = databaseInfoSupplier;
        this.transactionSupplier = transactionSupplier;
        this.nPlusOneDetector = nPlusOneDetector;
    }

    public List<ApplicationQueryEvent> map(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
        List<ApplicationQueryEvent> events = new ArrayList<>();

        long elapsedMs = execInfo.getElapsedTime();
        long elapsedNanos = elapsedMs * 1_000_000L;
        String errorType = null;
        String errorMessage = null;
        if (!execInfo.isSuccess() && execInfo.getThrowable() != null) {
            errorType = execInfo.getThrowable().getClass().getName();
            errorMessage = execInfo.getThrowable().getMessage();
        }

        TraceContextInfo ctx = traceContextSupplier != null ? traceContextSupplier.get() : null;
        String traceId = (ctx != null && ctx.traceId() != null) ? ctx.traceId() : UUID.randomUUID().toString();
        String spanId = (ctx != null && ctx.spanId() != null) ? ctx.spanId() : UUID.randomUUID().toString();
        String parentSpanId = ctx != null ? ctx.parentSpanId() : null;
        // Never invent a request id: a random one would make every query its own "request".
        String requestId = ctx != null ? ctx.requestId() : null;

        DatabaseInfo db = databaseInfoSupplier != null ? databaseInfoSupplier.get() : DatabaseInfo.UNKNOWN;
        if (db == null) {
            db = DatabaseInfo.UNKNOWN;
        }

        QueryRepositoryInfo repo = repositoryContextSupplier != null ? repositoryContextSupplier.get() : null;
        if (repo == null || repo.repositoryClass() == null) {
            repo = RepositoryMethodResolver.resolveCaller();
        }

        String transactionId = transactionSupplier != null ? transactionSupplier.get() : null;
        boolean slow = elapsedMs >= slowQueryThresholdMs.getAsLong();
        Instant startedAt = Instant.now().minusNanos(elapsedNanos);
        long perQueryMs = elapsedMs / Math.max(1, queryInfoList.size());

        for (QueryInfo queryInfo : queryInfoList) {
            String rawSql = queryInfo.getQuery();
            String normalizedSql = normalize(rawSql);
            String operationType = detectOperationType(normalizedSql);
            boolean nPlusOne = nPlusOneDetector != null
                    && nPlusOneDetector.record(requestId, normalizedSql, operationType, perQueryMs);

            events.add(new ApplicationQueryEvent(
                    UUID.randomUUID().toString(),
                    requestId,
                    traceId,
                    spanId,
                    parentSpanId,
                    applicationName,
                    db.product(),
                    db.catalog(),
                    db.host(),
                    db.port(),
                    db.user(),
                    rawSql,
                    normalizedSql,
                    operationType,
                    repo.repositoryClass(),
                    repo.methodName(),
                    elapsedMs,
                    elapsedNanos,
                    -1,
                    -1,
                    transactionId,
                    slow,
                    nPlusOne,
                    errorType,
                    errorMessage,
                    startedAt
            ));
        }
        return events;
    }

    public static String normalize(String sql) {
        if (sql == null) {
            return "";
        }
        String s = STRING_LITERAL.matcher(sql).replaceAll("?");
        s = NUMBER_LITERAL.matcher(s).replaceAll("?");
        s = IN_LIST.matcher(s).replaceAll("in (?)");
        return WHITESPACE.matcher(s).replaceAll(" ").trim();
    }

    private static String detectOperationType(String normalizedSql) {
        if (normalizedSql == null || normalizedSql.isBlank()) {
            return "UNKNOWN";
        }
        String upper = normalizedSql.toUpperCase();
        if (upper.startsWith("SELECT") || upper.startsWith("WITH")) return "SELECT";
        if (upper.startsWith("INSERT")) return "INSERT";
        if (upper.startsWith("UPDATE")) return "UPDATE";
        if (upper.startsWith("DELETE")) return "DELETE";
        return "COMMAND";
    }
}