//package com.bowerzlabs.kraftpulse.core;
//
//import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
//import com.bowerzlabs.kraftpulse.core.enrichment.EnrichmentPipeline;
//import com.bowerzlabs.kraftpulse.core.masking.MaskingEngine;
//import com.bowerzlabs.kraftpulse.core.store.EventStoreResolver;
//import com.bowerzlabs.kraftpulse.shared.config.KraftPulseSettings;
//import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
//import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
//
//public final class KraftPulseEntry {
//
//    private KraftPulseEntry() {
//    }
//
//    public static KraftPulseCaptureService start(KraftPulseSettings settings) {
//        if (!settings.isEnabled()) {
//            System.out.println("[KraftPulse] disabled — skipping startup");
//            return null;
//        }
//
//        System.out.println("[KraftPulse] starting — storage=" + settings.getStorage());
//
//        KraftPulseEventStore store = EventStoreResolver.create(settings.getStorage());
//
//        EnrichmentPipeline pipeline = new EnrichmentPipeline(
//                store,
//                new MaskingEngine(settings.getMasking()),
//                new NPlusOneDetector(settings.getNPlusOneThreshold())
//        );
//
//        return new KraftPulseCaptureService(store, pipeline);
//    }
//
//}

package com.bowerzlabs.kraftpulse.core;

import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.core.enrichment.EnrichmentPipeline;
import com.bowerzlabs.kraftpulse.core.masking.MaskingEngine;
import com.bowerzlabs.kraftpulse.core.store.EventStoreResolver;
import com.bowerzlabs.kraftpulse.shared.config.KraftPulseSettings;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Entry point for starting KraftPulse. Supports one default instance plus any number of
 * named instances (one per module in a modulith).
 */
public final class KraftPulseEntry {

    public static final String DEFAULT_INSTANCE = "default";

    private static final Map<String, KraftPulseCaptureService> INSTANCES = new ConcurrentHashMap<>();

    private KraftPulseEntry() {
    }

    /** Starts (or returns) the default instance. Backwards compatible. */
    public static KraftPulseCaptureService start(KraftPulseSettings settings) {
        return start(DEFAULT_INSTANCE, settings);
    }

    /** Starts a named instance. Calling again with the same id returns the running one. */
    public static KraftPulseCaptureService start(String instanceId, KraftPulseSettings settings) {
        if (!settings.isEnabled()) {
            System.out.println("[KraftPulse:" + instanceId + "] disabled — skipping startup");
            return null;
        }
        return INSTANCES.computeIfAbsent(instanceId, id -> create(id, settings));
    }

    public static Optional<KraftPulseCaptureService> get(String instanceId) {
        return Optional.ofNullable(INSTANCES.get(instanceId));
    }

    public static Map<String, KraftPulseCaptureService> all() {
        return Map.copyOf(INSTANCES);
    }

    /** Removes the instance from the registry and closes its store. */
    public static void stop(String instanceId) {
        KraftPulseCaptureService svc = INSTANCES.remove(instanceId);
        if (svc != null) {
            try {
                svc.close();
            } catch (RuntimeException e) {
                System.err.println("[KraftPulse:" + instanceId + "] error on stop: " + e);
            }
        }
    }

    private static KraftPulseCaptureService create(String id, KraftPulseSettings settings) {
        System.out.println("[KraftPulse:" + id + "] starting — storage=" + settings.getStorage());

        KraftPulseEventStore store = EventStoreResolver.create(settings.getStorage());
        EnrichmentPipeline pipeline = new EnrichmentPipeline(
                store,
                new MaskingEngine(settings.getMasking()),
                new NPlusOneDetector(settings.getNPlusOneThreshold())
        );
        return new KraftPulseCaptureService(store, pipeline);
    }
}