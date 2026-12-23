package com.bowerzlabs.kraftpulse.core.enrichment;

import com.bowerzlabs.kraftpulse.core.masking.MaskingEngine;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import com.bowerzlabs.kraftpulse.shared.model.*;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;

import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

public final class EnrichmentPipeline {

    private static final Logger LOG = Logger.getLogger(EnrichmentPipeline.class.getName());

    private final KraftPulseEventStore store;
    private final MaskingEngine maskingEngine;
    private final NPlusOneDetector nPlusOneDetector;

    public EnrichmentPipeline(
            KraftPulseEventStore store,
            MaskingEngine maskingEngine,
            NPlusOneDetector nPlusOneDetector
    ) {
        this.store = Objects.requireNonNull(store);
        this.maskingEngine = Objects.requireNonNull(maskingEngine);
        this.nPlusOneDetector =
                Objects.requireNonNull(nPlusOneDetector);
    }

    public void onQueryCompleted(ApplicationQueryEvent query) {
//        LOG.info("onQueryCompleted " + query);
//        ApplicationQueryEvent masked = query.withSql(
//                maskingEngine.mask(query.sql())
//        );

        store.saveQuery(query);
    }


    public void onRequestCompleted(ApplicationInboundHttpRequestEvent request) {
//        LOG.info("onRequestCompleted started" + request);

        store.saveRequest(request);

//        if (!warnings.isEmpty()) {
//            log.debug(
//                    "N+1 patterns detected: traceId={}, count={}",
//                    request.traceId(),
//                    warnings.size()
//            );
//        }
//        LOG.info("onRequestCompleted completed" + request);
    }


    public void onExceptionCaptured(ApplicationExceptionEvent event) {
//        LOG.info("onExceptionCaptured started" + event);

        // Mask headers map using the engine's built-in field rule checker
        Map<String, String> safeHeaders = maskingEngine.maskFields(event.headers());

        // Create the masked copy
        ApplicationExceptionEvent maskedEvent = event.withMaskedHeaders(safeHeaders);

        // Save to store
        store.saveException(maskedEvent);

//        LOG.info("onExceptionCaptured completed" + event);
    }


//    public void onLifecycleCaptured(LifecycleEvent event) {
//        store.saveLifecycle(event);
//    }
//

    public void onScheduledJobCompleted(ApplicationJobScheduledJobEvent event) {
        store.saveScheduledJob(event);
    }

    public void onOutboundCallCompleted(ApplicationOutboundHttpRequestEvent event) {
        LOG.info("onOutboundCallCompleted " + event);
        store.saveOutbound(event);
    }


}
