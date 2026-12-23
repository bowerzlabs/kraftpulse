package com.bowerzlabs.kraftpulse.core.analysis;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationQueryEvent;
import com.bowerzlabs.kraftpulse.shared.model.NPlusOneWarningEvent;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class NPlusOneQueryAnalyzer {

    private final int thresholdCount;
    // Map<TraceId, Map<QueryFingerprint, List<ApplicationQueryEvent>>>
    private final Map<String, Map<String, List<ApplicationQueryEvent>>> traceQueryTracker = new ConcurrentHashMap<>();

    public NPlusOneQueryAnalyzer(int thresholdCount) {
        this.thresholdCount = thresholdCount > 1 ? thresholdCount : 5;
    }

    /**
     * Evaluates an incoming query event against active trace context to detect N+1 cascades.
     *
     * @return Optional containing NPlusOneWarningEvent if a cascade threshold is reached, else Optional.empty().
     */
    public Optional<NPlusOneWarningEvent> inspectQuery(ApplicationQueryEvent query) {
        if (query.traceId() == null || query.traceId().isBlank() || query.normalizedQuery() == null) {
            return Optional.empty();
        }

        String fingerprint = computeFingerprint(query.repositoryClass(), query.repositoryMethod(), query.normalizedQuery());
        
        Map<String, List<ApplicationQueryEvent>> queryMap = traceQueryTracker.computeIfAbsent(
                query.traceId(), 
                k -> new ConcurrentHashMap<>()
        );

        List<ApplicationQueryEvent> occurrences = queryMap.computeIfAbsent(fingerprint, k -> Collections.synchronizedList(new ArrayList<>()));
        occurrences.add(query);

        // Check if cascade threshold has been breached
        if (occurrences.size() == thresholdCount) {
            long totalDuration = 0;
            List<String> sampleSpans = new ArrayList<>();

            synchronized (occurrences) {
                for (ApplicationQueryEvent event : occurrences) {
                    totalDuration += event.durationMs();
                    if (sampleSpans.size() < 5 && event.spanId() != null) {
                        sampleSpans.add(event.spanId());
                    }
                }
            }

            String warningId = sha256Hex(query.traceId() + "|" + fingerprint);

            NPlusOneWarningEvent warning = new NPlusOneWarningEvent(
                    warningId,
                    query.traceId(),
                    query.parentSpanId(),
                    query.applicationName(),
                    query.databaseType(),
                    query.repositoryClass(),
                    query.repositoryMethod(),
                    query.normalizedQuery(),
                    occurrences.size(),
                    totalDuration,
                    sampleSpans,
                    Instant.now()
            );

            return Optional.of(warning);
        }

        return Optional.empty();
    }

    /**
     * Clears tracked trace state once an HTTP request or background span completes execution.
     */
    public void clearTraceContext(String traceId) {
        if (traceId != null) {
            traceQueryTracker.remove(traceId);
        }
    }

    private String computeFingerprint(String repoClass, String repoMethod, String normalizedQuery) {
        return (repoClass != null ? repoClass : "") + "#" +
               (repoMethod != null ? repoMethod : "") + "|" +
               normalizedQuery;
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return UUID.nameUUIDFromBytes(input.getBytes(StandardCharsets.UTF_8)).toString();
        }
    }
}