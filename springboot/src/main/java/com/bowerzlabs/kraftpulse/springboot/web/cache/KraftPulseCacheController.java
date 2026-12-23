package com.bowerzlabs.kraftpulse.springboot.web.cache;

import com.bowerzlabs.kraftpulse.shared.model.ApplicationCacheEvent;
import com.bowerzlabs.kraftpulse.springboot.cache.InMemoryCacheEventBuffer;
import com.bowerzlabs.kraftpulse.springboot.cache.InMemoryCacheEventBuffer.CacheStats;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Cache activity since startup. Not per module: caches are shared infrastructure. */
@RestController
@RequestMapping("/kraft/pulse/api/cache")
public class KraftPulseCacheController {

    private final ObjectProvider<InMemoryCacheEventBuffer> buffer;

    public KraftPulseCacheController(ObjectProvider<InMemoryCacheEventBuffer> buffer) {
        this.buffer = buffer;
    }

    @GetMapping("/stats")
    public List<CacheStats> stats() {
        InMemoryCacheEventBuffer b = buffer.getIfAvailable();
        return b == null ? List.of() : b.stats();
    }

    @GetMapping("/events")
    public List<ApplicationCacheEvent> events(@RequestParam(defaultValue = "50") int limit) {
        InMemoryCacheEventBuffer b = buffer.getIfAvailable();
        return b == null ? List.of() : b.recent(Math.max(1, Math.min(limit, 500)));
    }
}