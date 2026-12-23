package com.bowerzlabs.kraftpulse.springboot.cache;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationCacheEvent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Test sink that remembers every event and its precise duration. */
final class CapturingSink implements CacheEventSink {

    final List<ApplicationCacheEvent> events = new CopyOnWriteArrayList<>();
    final List<Long> nanos = new CopyOnWriteArrayList<>();

    @Override
    public void accept(ApplicationCacheEvent event, long durationNanos) {
        events.add(event);
        nanos.add(durationNanos);
    }

    ApplicationCacheEvent last() {
        return events.get(events.size() - 1);
    }

    long lastNanos() {
        return nanos.get(nanos.size() - 1);
    }

    List<String> actions() {
        return events.stream().map(ApplicationCacheEvent::action).toList();
    }
}