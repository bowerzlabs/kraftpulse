package com.bowerzlabs.kraftpulse.shared.response;

import java.util.List;

public record ApplicationDetails(
        String appName,
        String appVersion,
        String jvmVersion,
        String jvmVendor,
        String springBootVersion,
        String osName,
        String osArch,
        List<String> activeProfiles,
        String kraftPulseVersion,
        long maxMemoryMb,
        long totalMemoryMb,
        long freeMemoryMb
) {
    public ApplicationDetails {
        activeProfiles = activeProfiles == null
                ? List.of()
                : List.copyOf(activeProfiles);
    }
}