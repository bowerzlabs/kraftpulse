package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support;

public final class Redirects {

    private Redirects() {
    }

    /** Redirects to {@code returnTo} when it is a local path, otherwise to {@code fallback}. Prevents open redirects. */
    public static String to(String returnTo, String fallback) {
        return "redirect:" + (isLocalPath(returnTo) ? returnTo : fallback);
    }

    private static boolean isLocalPath(String path) {
        return path != null
                && path.startsWith("/")
                && !path.startsWith("//")
                && path.indexOf('\\') < 0
                && path.indexOf('{') < 0
                && path.indexOf('}') < 0
                && path.chars().noneMatch(Character::isISOControl);
    }
}