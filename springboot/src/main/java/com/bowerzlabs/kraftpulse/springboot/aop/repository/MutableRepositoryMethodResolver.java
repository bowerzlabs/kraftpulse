package com.bowerzlabs.kraftpulse.springboot.aop.repository;

import com.bowerzlabs.kraftpulse.core.spi.RepositoryMethodResolver;

/**
 * Thread-local holder for the Spring Data repository call currently running on this thread.
 * Module: springboot-starter
 */
public class MutableRepositoryMethodResolver implements RepositoryMethodResolver {

    private final ThreadLocal<RepositoryMethodInfo> current = new ThreadLocal<>();

    public void recordForCurrentThread(String repositoryClass, String methodName) {
        current.set(new RepositoryMethodInfo(repositoryClass, methodName));
    }

    public RepositoryMethodInfo current() {
        return current.get();
    }

    /** Restores the outer call (or clears), so nested repository calls keep the outer label. */
    public void restore(RepositoryMethodInfo previous) {
        if (previous == null) {
            current.remove();
        } else {
            current.set(previous);
        }
    }

    public void clearForCurrentThread() {
        current.remove();
    }

    @Override
    public RepositoryMethodInfo resolve(String threadContextKey) {
        return current.get();
    }
}