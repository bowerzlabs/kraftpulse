package com.bowerzlabs.kraftpulse.springboot.aop.repository;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.Advisor;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.data.repository.Repository;

import java.util.Arrays;

/**
 * Adds an interceptor to every Spring Data repository proxy. No AspectJ needed.
 * Register as a STATIC @Bean, only when spring-data-commons is on the classpath.
 * Module: springboot-starter
 */
public class RepositoryInterceptorPostProcessor implements BeanPostProcessor {

    private final ObjectProvider<MutableRepositoryMethodResolver> resolverProvider;

    public RepositoryInterceptorPostProcessor(ObjectProvider<MutableRepositoryMethodResolver> resolverProvider) {
        this.resolverProvider = resolverProvider;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!(bean instanceof Repository<?, ?>) || !(bean instanceof Advised advised)) {
            return bean;
        }
        for (Advisor advisor : advised.getAdvisors()) {
            if (advisor.getAdvice() instanceof RepositoryMethodInterceptor) {
                return bean; // already instrumented
            }
        }
        String repositoryName = Arrays.stream(AopProxyUtils.proxiedUserInterfaces(bean))
                .filter(i -> Repository.class.isAssignableFrom(i) && !i.getName().startsWith("org.springframework."))
                .map(Class::getName)
                .findFirst()
                .orElse(beanName);
        try {
            advised.addAdvice(0, new RepositoryMethodInterceptor(repositoryName, resolverProvider));
        } catch (Exception ignored) {
            // frozen proxy: skip, the stack-based fallback still labels queries
        }
        return bean;
    }

    private static final class RepositoryMethodInterceptor implements MethodInterceptor {

        private final String repositoryName;
        private final ObjectProvider<MutableRepositoryMethodResolver> resolverProvider;

        RepositoryMethodInterceptor(String repositoryName,
                                    ObjectProvider<MutableRepositoryMethodResolver> resolverProvider) {
            this.repositoryName = repositoryName;
            this.resolverProvider = resolverProvider;
        }

        @Override
        public Object invoke(MethodInvocation invocation) throws Throwable {
            MutableRepositoryMethodResolver resolver = resolverProvider.getIfAvailable();
            if (resolver == null || invocation.getMethod().getDeclaringClass() == Object.class) {
                return invocation.proceed();
            }
            var previous = resolver.current();
            resolver.recordForCurrentThread(repositoryName, invocation.getMethod().getName());
            try {
                return invocation.proceed();
            } finally {
                resolver.restore(previous);
            }
        }
    }
}