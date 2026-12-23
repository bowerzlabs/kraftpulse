package com.bowerzlabs.kraftpulse.core.spi;

/**
 * Maps a raw JDBC query span back to the Spring Data repository method that
 * issued it (e.g. OrderRepository.findPending()) — the core "why" that plain
 * OTel/Jaeger can never show. Spring adapter implements this via AOP around
 * repository proxies; framework-agnostic core just consumes the result.
 */
public interface RepositoryMethodResolver {

    RepositoryMethodInfo resolve(String threadContextKey);

    record RepositoryMethodInfo(String repositoryClass, String methodName) {}
}