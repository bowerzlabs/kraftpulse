package com.bowerzlabs.kraftpulse.springboot.cache;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationCacheEvent;

/**
 * Receives every captured cache event. Declare more beans of this type, for example one that
 * persists events, and the recorder feeds all of them.
 */
@FunctionalInterface
public interface CacheEventSink {

    /**
     * @param durationNanos precise duration. The event itself only carries whole milliseconds, which
     *                      is 0 for almost every in-memory cache call.
     */
    void accept(ApplicationCacheEvent event, long durationNanos);
}