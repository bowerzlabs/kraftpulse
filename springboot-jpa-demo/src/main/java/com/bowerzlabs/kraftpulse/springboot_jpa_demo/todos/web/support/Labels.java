package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.web.support;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Priority;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Wording and Tailwind class lookups used by the templates. Class names are written out in full here,
 * because the Tailwind build scans this folder (see @source in main.css).
 */
public final class Labels {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");

    private Labels() {
    }

    /** A status change offered on the detail page. */
    public record Transition(TodoStatus to, String label, boolean primary) {
    }

    // ------------------------------------------------------------------ words

    public static String status(TodoStatus status) {
        return switch (status) {
            case OPEN -> "Open";
            case IN_PROGRESS -> "In progress";
            case DONE -> "Done";
            case ARCHIVED -> "Archived";
        };
    }

    public static String priority(Priority priority) {
        return switch (priority) {
            case LOW -> "Low";
            case MEDIUM -> "Medium";
            case HIGH -> "High";
            case URGENT -> "Urgent";
        };
    }

    public static List<Transition> transitions(TodoStatus status) {
        return switch (status) {
            case OPEN -> List.of(
                    new Transition(TodoStatus.DONE, "Mark as done", true),
                    new Transition(TodoStatus.IN_PROGRESS, "Start work", false),
                    new Transition(TodoStatus.ARCHIVED, "Archive", false));
            case IN_PROGRESS -> List.of(
                    new Transition(TodoStatus.DONE, "Mark as done", true),
                    new Transition(TodoStatus.OPEN, "Move back to open", false),
                    new Transition(TodoStatus.ARCHIVED, "Archive", false));
            case DONE -> List.of(
                    new Transition(TodoStatus.OPEN, "Reopen", true),
                    new Transition(TodoStatus.ARCHIVED, "Archive", false));
            case ARCHIVED -> List.of(
                    new Transition(TodoStatus.OPEN, "Restore", true));
        };
    }

    // ------------------------------------------------------------------ classes

    public static String statusPill(TodoStatus status) {
        return switch (status) {
            case OPEN -> "bg-ink/5 text-ink-soft";
            case IN_PROGRESS -> "bg-progress/10 text-progress";
            case DONE -> "bg-done/10 text-done";
            case ARCHIVED -> "bg-line/70 text-ink-soft";
        };
    }

    public static String statusDot(TodoStatus status) {
        return switch (status) {
            case OPEN -> "bg-ink-soft";
            case IN_PROGRESS -> "bg-progress";
            case DONE -> "bg-done";
            case ARCHIVED -> "bg-low";
        };
    }

    public static String statusBar(TodoStatus status) {
        return switch (status) {
            case OPEN -> "bg-ink/25";
            case IN_PROGRESS -> "bg-progress";
            case DONE -> "bg-done";
            case ARCHIVED -> "bg-line";
        };
    }

    public static String prioritySpine(Priority priority) {
        return switch (priority) {
            case LOW -> "bg-line";
            case MEDIUM -> "bg-progress/60";
            case HIGH -> "bg-high";
            case URGENT -> "bg-urgent";
        };
    }

    public static String priorityText(Priority priority) {
        return switch (priority) {
            case LOW -> "text-ink-soft";
            case MEDIUM -> "text-progress";
            case HIGH -> "text-high";
            case URGENT -> "text-urgent";
        };
    }

    // ------------------------------------------------------------------ due dates

    private static boolean finished(TodoStatus status) {
        return status == TodoStatus.DONE || status == TodoStatus.ARCHIVED;
    }

    public static String dueText(LocalDate due, TodoStatus status) {
        if (due == null) {
            return "No due date";
        }
        if (finished(status)) {
            return date(due);
        }
        long days = ChronoUnit.DAYS.between(LocalDate.now(), due);
        if (days < -1) {
            return (-days) + " days overdue";
        }
        if (days == -1) {
            return "1 day overdue";
        }
        if (days == 0) {
            return "Due today";
        }
        if (days == 1) {
            return "Due tomorrow";
        }
        if (days <= 7) {
            return "Due in " + days + " days";
        }
        return date(due);
    }

    public static String dueClass(LocalDate due, TodoStatus status) {
        if (due == null || finished(status)) {
            return "text-ink-soft";
        }
        long days = ChronoUnit.DAYS.between(LocalDate.now(), due);
        if (days < 0) {
            return "font-medium text-urgent";
        }
        if (days <= 2) {
            return "font-medium text-high";
        }
        return "text-ink-soft";
    }

    // ------------------------------------------------------------------ dates and numbers

    public static String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    public static String dateTime(Instant instant) {
        return instant == null ? "" : DATE_TIME.format(instant.atZone(ZoneId.systemDefault()));
    }

    public static String ago(Instant instant) {
        if (instant == null) {
            return "";
        }
        Duration since = Duration.between(instant, Instant.now());
        long minutes = since.toMinutes();
        if (minutes < 1) {
            return "just now";
        }
        if (minutes < 60) {
            return minutes + " min ago";
        }
        long hours = since.toHours();
        if (hours < 24) {
            return hours + (hours == 1 ? " hour ago" : " hours ago");
        }
        long days = since.toDays();
        if (days < 7) {
            return days + (days == 1 ? " day ago" : " days ago");
        }
        return DATE.format(instant.atZone(ZoneId.systemDefault()));
    }

    public static int percent(Long part, Long whole) {
        if (part == null || whole == null || whole == 0) {
            return 0;
        }
        return (int) Math.round(part * 100.0 / whole);
    }

    public static String plural(long count, String one, String many) {
        return count + " " + (count == 1 ? one : many);
    }

    /** Returns the colour only when it is a plain hex value, so it is safe to place in a style attribute. */
    public static String safeColor(String color) {
        return color != null && HEX_COLOR.matcher(color).matches() ? color : null;
    }

    /** Encodes a value for use inside a query string. */
    public static String urlEncode(String value) {
        return value == null ? "" : java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}