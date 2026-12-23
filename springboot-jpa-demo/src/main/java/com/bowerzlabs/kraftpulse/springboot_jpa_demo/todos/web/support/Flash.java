package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** One-time messages shown after a redirect. */
public final class Flash {

    private Flash() {
    }

    public static void success(RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flash", message);
        redirect.addFlashAttribute("flashType", "success");
    }

    public static void error(RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flash", message);
        redirect.addFlashAttribute("flashType", "error");
    }
}