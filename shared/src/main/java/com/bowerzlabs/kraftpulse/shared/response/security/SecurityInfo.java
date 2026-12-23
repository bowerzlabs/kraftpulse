package com.bowerzlabs.kraftpulse.shared.response.security;

import java.util.List;

public record SecurityInfo(boolean authenticated, String principal, List<String> authorities, String authenticationType) {}
