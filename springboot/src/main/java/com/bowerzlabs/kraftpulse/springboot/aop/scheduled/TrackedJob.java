package com.bowerzlabs.kraftpulse.springboot.aop.scheduled;

import java.lang.annotation.*;

/**
 * Marks any Spring bean method as a background job so KraftPulse records it
 * (queue consumers, @EventListener work, manual executor tasks, Quartz job bodies...).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface TrackedJob {
    /** Defaults to Class#method. */
    String name() default "";
    /** Defaults to the class's package. */
    String group() default "";
    /** Shown as the job's execution type. */
    String type() default "BACKGROUND";
}