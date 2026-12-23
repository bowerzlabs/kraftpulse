package com.bowerzlabs.kraftpulse.shared.config;

public record RetentionSettings(
        long maxAgeHours,
        long maxEvents
) {
  public RetentionSettings() {
    this(24*7L, 50_000L);
  }
}
