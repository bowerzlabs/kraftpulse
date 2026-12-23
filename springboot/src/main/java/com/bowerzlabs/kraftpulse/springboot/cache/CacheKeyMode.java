package com.bowerzlabs.kraftpulse.springboot.cache;

/** How cache keys are stored on events. Keys often contain ids or emails, so choose deliberately. */
public enum CacheKeyMode {
    /** The key as text, truncated to kraftpulse.cache.max-key-length. */
    FULL,
    /** A short SHA-256 prefix: lets you spot repeated keys without revealing them. */
    HASH,
    /** Never stored; every event shows "*". */
    NONE
}