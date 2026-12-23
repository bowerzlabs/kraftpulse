package com.bowerzlabs.kraftpulse.springboot.web.modules;

import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseStoreSelector;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Duration;
import java.util.List;

@RestController
public class KraftPulseModulesController {

    /** Same prefix the other dashboard controllers use. */
    private static final String BASE = "/kraft/pulse";

    public record ModulesResponse(String current, List<KraftPulseStoreSelector.ModuleInfo> modules) {
    }

    private final KraftPulseStoreSelector selector;

    public KraftPulseModulesController(KraftPulseStoreSelector selector) {
        this.selector = selector;
    }

    /** Active modules (default first) and the one this browser is currently viewing. */
    @GetMapping(BASE + "/api/modules")
    public ModulesResponse modules() {
        return new ModulesResponse(selector.currentModule().name(), selector.modules());
    }

    /** Remembers the module in a cookie, so the dashboard's API calls follow it, then opens the dashboard. */
    @GetMapping(BASE + "/switch")
    public ResponseEntity<Void> switchModule(@RequestParam("module") String module, HttpServletRequest request) {
        if (!selector.exists(module)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown KraftPulse module: " + module);
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.SET_COOKIE, cookieFor(module, request).toString())
                .location(URI.create(BASE + "/"))
                .build();
    }

    /** Same as /switch but answers 204 instead of redirecting, for the dashboard's module dropdown. */
    @GetMapping(BASE + "/api/modules/select")
    public ResponseEntity<Void> select(@RequestParam("module") String module, HttpServletRequest request) {
        if (!selector.exists(module)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown KraftPulse module: " + module);
        }
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookieFor(module, request).toString())
                .build();
    }

    /** Choosing the default instance clears the cookie. */
    private ResponseCookie cookieFor(String module, HttpServletRequest request) {
        boolean isDefault = selector.modules().get(0).name().equals(module);
        return ResponseCookie.from(KraftPulseStoreSelector.COOKIE, isDefault ? "" : module)
                .path(BASE)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(isDefault ? Duration.ZERO : Duration.ofDays(30))
                .build();
    }
}