package com.bowerzlabs.kraftpulse.springboot.cache;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.util.ClassUtils;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

/**
 * Wraps every {@link CacheManager} bean so the caches it hands out report their operations.
 *
 * <p>The manager is wrapped with a class-based proxy rather than a plain decorator, so the bean
 * keeps its concrete type: code that injects {@code RedisCacheManager} or
 * {@code CaffeineCacheManager} directly still works. A manager that cannot be proxied (a final
 * class, for example) is left alone, because capturing cache events is never worth breaking startup.
 *
 * <p>Register as a static @Bean so this post-processor does not force early creation of its
 * configuration class.
 */
public final class CacheCaptureBeanPostProcessor implements BeanPostProcessor {

    private static final Logger LOG = LoggerFactory.getLogger(CacheCaptureBeanPostProcessor.class);

    private final Supplier<CacheCaptureRecorder> recorder;

    public CacheCaptureBeanPostProcessor(ObjectProvider<CacheCaptureRecorder> recorder) {
        this(lazy(recorder));
    }

    public CacheCaptureBeanPostProcessor(Supplier<CacheCaptureRecorder> recorder) {
        this.recorder = recorder;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!(bean instanceof CacheManager manager) || bean instanceof KraftPulseCaptured) {
            return bean;
        }
        try {
            ConcurrentMap<String, KraftPulseCache> wrapped = new ConcurrentHashMap<>();
            ProxyFactory factory = new ProxyFactory(manager);
            factory.setProxyTargetClass(true);
            factory.addInterface(KraftPulseCaptured.class);
            factory.addAdvice((MethodInterceptor) invocation -> intercept(invocation, wrapped));
            Object proxy = factory.getProxy(ClassUtils.getDefaultClassLoader());
            LOG.info("KraftPulse is capturing cache events for '{}' ({})", beanName, manager.getClass().getName());
            return proxy;
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("KraftPulse cannot capture cache events for '{}' ({}): {}",
                    beanName, manager.getClass().getName(), e.toString());
            return bean;
        }
    }

    private Object intercept(MethodInvocation invocation, ConcurrentMap<String, KraftPulseCache> wrapped)
            throws Throwable {
        Object result = invocation.proceed();
        if (result instanceof Cache cache
                && !(result instanceof KraftPulseCache)
                && "getCache".equals(invocation.getMethod().getName())
                && invocation.getArguments().length == 1) {
            KraftPulseCache existing = wrapped.get(cache.getName());
            if (existing != null && existing.delegate() == cache) {
                return existing;
            }
            KraftPulseCache created = new KraftPulseCache(cache, recorder);
            wrapped.put(cache.getName(), created);
            return created;
        }
        return result;
    }

    /** Resolves the recorder on first use: caches can be called before every bean is ready. */
    static Supplier<CacheCaptureRecorder> lazy(ObjectProvider<CacheCaptureRecorder> provider) {
        return new Supplier<>() {
            private volatile CacheCaptureRecorder value;

            @Override
            public CacheCaptureRecorder get() {
                CacheCaptureRecorder current = value;
                if (current == null) {
                    try {
                        current = provider.getIfAvailable();
                    } catch (RuntimeException e) { // still being created: try again on the next call
                        return null;
                    }
                    value = current;
                }
                return current;
            }
        };
    }
}