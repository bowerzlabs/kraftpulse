//package com.bowerzlabs.kraftpulse.springboot.database.jdbc;
//
//import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
//import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
//import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
//import com.bowerzlabs.kraftpulse.shared.context.RequestScope;
//import com.bowerzlabs.kraftpulse.shared.model.ApplicationQueryEvent;
//import com.bowerzlabs.kraftpulse.sniffer.jdbc.*;
//import com.bowerzlabs.kraftpulse.springboot.aop.repository.MutableRepositoryMethodResolver;
//import com.bowerzlabs.kraftpulse.springboot.config.KraftPulseProperties;
//import net.ttddyy.dsproxy.support.ProxyDataSource;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.BeansException;
//import org.springframework.beans.factory.ObjectProvider;
//import org.springframework.beans.factory.config.BeanPostProcessor;
//import org.springframework.transaction.support.TransactionSynchronizationManager;
//
//import javax.sql.DataSource;
//import java.util.concurrent.atomic.AtomicReference;
//
///**
// * Wraps the application's DataSource(s) with datasource-proxy and reports every query.
// * Register ONCE, as a static @Bean (not also via @Import).
// * Module: springboot-starter
// */
//public class JdbcDatasourceProxyBeanProcessor implements BeanPostProcessor {
//
//    private static final Logger LOG = LoggerFactory.getLogger(JdbcDatasourceProxyBeanProcessor.class);
//
//    private final ObjectProvider<KraftPulseCaptureService> captureProvider;
//    private final ObjectProvider<MutableRepositoryMethodResolver> resolverProvider;
//    private final ObjectProvider<KraftPulseProperties> propertiesProvider;
//    private final ObjectProvider<TraceProvider> traceProviderProvider;
//    private final ObjectProvider<com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector> detectorProvider;
//    private final String applicationName;
//
//    public JdbcDatasourceProxyBeanProcessor(
//            ObjectProvider<KraftPulseCaptureService> captureProvider,
//            ObjectProvider<MutableRepositoryMethodResolver> resolverProvider,
//            ObjectProvider<KraftPulseProperties> propertiesProvider,
//            ObjectProvider<TraceProvider> traceProviderProvider,
//            ObjectProvider<com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector> detectorProvider,
//            String applicationName
//    ) {
//        this.captureProvider = captureProvider;
//        this.resolverProvider = resolverProvider;
//        this.propertiesProvider = propertiesProvider;
//        this.traceProviderProvider = traceProviderProvider;
//        this.detectorProvider = detectorProvider;
//        this.applicationName = applicationName;
//    }
//
//    @Override
//    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
//        if (!(bean instanceof DataSource dataSource) || shouldSkip(dataSource, beanName)) {
//            return bean;
//        }
//
//        DatabaseInfoResolver databaseInfo = new DatabaseInfoResolver(dataSource);
//        AtomicReference<JdbcQueryEventMapper> mapperRef = new AtomicReference<>();
//
//        JdbcQueryExecutionListener listener = new JdbcQueryExecutionListener((execInfo, queryInfoList) -> {
//            try {
//                KraftPulseCaptureService capture = captureProvider.getIfAvailable();
//                if (capture == null) {
//                    return;
//                }
//                JdbcQueryEventMapper mapper = mapperRef.get();
//                if (mapper == null) {
//                    mapper = buildMapper(databaseInfo);
//                    mapperRef.compareAndSet(null, mapper);
//                }
//                for (ApplicationQueryEvent event : mapper.map(execInfo, queryInfoList)) {
//                    capture.captureQueryEvent(event);
//                }
//            } catch (Exception e) {
//                // Observability must never break the host application.
//                LOG.debug("KraftPulse could not record a query", e);
//            }
//        });
//
//        return JdbcDataSourceProxy.wrap(dataSource, listener, beanName);
//    }
//
//    private boolean shouldSkip(DataSource dataSource, String beanName) {
//        return dataSource instanceof ProxyDataSource
//                || dataSource.getClass().getName().startsWith("com.bowerzlabs.kraftpulse.")
//                || (beanName != null && beanName.toLowerCase().contains("kraftpulse"));
//    }
//
//    private JdbcQueryEventMapper buildMapper(DatabaseInfoResolver databaseInfo) {
//        return new JdbcQueryEventMapper(
//                applicationName,
//                () -> {
//                    KraftPulseProperties p = propertiesProvider.getIfAvailable();
//                    return p != null ? p.getSlowQueryThresholdMs() : 100L;
//                },
//                () -> {
//                    TraceProvider tp = traceProviderProvider.getIfAvailable();
//                    TraceContext tc = tp != null ? tp.currentContext() : null;
//                    String requestId = RequestScope.current();
//                    if (requestId == null && tc != null) {
//                        requestId = tc.requestId();
//                    }
//                    return new JdbcQueryEventMapper.TraceContextInfo(
//                            tc != null ? tc.traceId() : null,
//                            tc != null ? tc.spanId() : null,
//                            null,
//                            requestId
//                    );
//                },
//                () -> {
//                    MutableRepositoryMethodResolver resolver = resolverProvider.getIfAvailable();
//                    if (resolver == null) {
//                        return null;
//                    }
//                    var info = resolver.resolve("");
//                    return info == null ? null : new QueryRepositoryInfo(info.repositoryClass(), info.methodName());
//                },
//                databaseInfo::get,
//                JdbcDatasourceProxyBeanProcessor::currentTransactionName,
//                detectorProvider.getIfAvailable()
//        );
//    }
//
//    private static String currentTransactionName() {
//        try {
//            return TransactionSynchronizationManager.getCurrentTransactionName();
//        } catch (Throwable t) { // spring-tx not on the classpath
//            return null;
//        }
//    }
//
//
//}

package com.bowerzlabs.kraftpulse.springboot.database.jdbc;

import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.core.trace.TraceContext;
import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
import com.bowerzlabs.kraftpulse.shared.config.KraftPulseSettings;
import com.bowerzlabs.kraftpulse.shared.context.RequestScope;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import com.bowerzlabs.kraftpulse.shared.model.ApplicationQueryEvent;
import com.bowerzlabs.kraftpulse.sniffer.jdbc.*;
import com.bowerzlabs.kraftpulse.springboot.aop.repository.MutableRepositoryMethodResolver;
import com.bowerzlabs.kraftpulse.springboot.config.KraftPulseProperties;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseModuleRegistry;
import net.ttddyy.dsproxy.support.ProxyDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Wraps the application's DataSource(s) with datasource-proxy and reports every query.
 * A datasource is shared by all modules, so each query is routed to the module whose code issued
 * it (innermost application frame, or the thread's KraftPulseModuleContext if one is set).
 * Without a registry, everything goes to the single capture service as before.
 * Register ONCE, as a static @Bean (not also via @Import).
 * Module: springboot-starter
 */
public class JdbcDatasourceProxyBeanProcessor implements BeanPostProcessor {

    private static final Logger LOG = LoggerFactory.getLogger(JdbcDatasourceProxyBeanProcessor.class);

    private final ObjectProvider<KraftPulseCaptureService> captureProvider;
    private final ObjectProvider<MutableRepositoryMethodResolver> resolverProvider;
    private final ObjectProvider<KraftPulseProperties> propertiesProvider;
    private final ObjectProvider<TraceProvider> traceProviderProvider;
    private final ObjectProvider<NPlusOneDetector> detectorProvider;
    private final ObjectProvider<KraftPulseModuleRegistry> registryProvider;
    private final String applicationName;

    public JdbcDatasourceProxyBeanProcessor(
            ObjectProvider<KraftPulseCaptureService> captureProvider,
            ObjectProvider<MutableRepositoryMethodResolver> resolverProvider,
            ObjectProvider<KraftPulseProperties> propertiesProvider,
            ObjectProvider<TraceProvider> traceProviderProvider,
            ObjectProvider<NPlusOneDetector> detectorProvider,
            ObjectProvider<KraftPulseModuleRegistry> registryProvider,
            String applicationName
    ) {
        this.captureProvider = captureProvider;
        this.resolverProvider = resolverProvider;
        this.propertiesProvider = propertiesProvider;
        this.traceProviderProvider = traceProviderProvider;
        this.detectorProvider = detectorProvider;
        this.registryProvider = registryProvider;
        this.applicationName = applicationName;
    }

    /** Where one query goes: the capture service, its slow-query settings and its N+1 detector. */
    private record Target(String name,
                          KraftPulseCaptureService capture,
                          KraftPulseSettings settings,
                          NPlusOneDetector detector) {
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!(bean instanceof DataSource dataSource) || shouldSkip(dataSource, beanName)) {
            return bean;
        }

        DatabaseInfoResolver databaseInfo = new DatabaseInfoResolver(dataSource);
        // One mapper per module for this datasource: thresholds and detectors differ per module.
        ConcurrentMap<String, JdbcQueryEventMapper> mappers = new ConcurrentHashMap<>();

        JdbcQueryExecutionListener listener = new JdbcQueryExecutionListener((execInfo, queryInfoList) -> {
            try {
                Target target = resolveTarget();
                if (target.capture() == null) {
                    return;
                }
                JdbcQueryEventMapper mapper =
                        mappers.computeIfAbsent(target.name(), n -> buildMapper(databaseInfo, target));
                for (ApplicationQueryEvent event : mapper.map(execInfo, queryInfoList)) {
                    target.capture().captureQueryEvent(event);
                }
            } catch (Exception e) {
                // Observability must never break the host application.
                LOG.debug("KraftPulse could not record a query", e);
            }
        });

        return JdbcDataSourceProxy.wrap(dataSource, listener, beanName);
    }

    private Target resolveTarget() {
        KraftPulseModuleRegistry registry = registryProvider.getIfAvailable();
        if (registry != null) {
            KraftPulseModuleRegistry.Module m = registry.resolveFromStack();
            return new Target(m.name(), m.capture(), m.settings(), m.detector());
        }
        return new Target("default",
                captureProvider.getIfAvailable(),
                propertiesProvider.getIfAvailable(),
                detectorProvider.getIfAvailable());
    }

    private boolean shouldSkip(DataSource dataSource, String beanName) {
        return dataSource instanceof ProxyDataSource
                || dataSource.getClass().getName().startsWith("com.bowerzlabs.kraftpulse.")
                || (beanName != null && beanName.toLowerCase().contains("kraftpulse"));
    }

    private JdbcQueryEventMapper buildMapper(DatabaseInfoResolver databaseInfo, Target target) {
        return new JdbcQueryEventMapper(
                applicationName,
                () -> {
                    KraftPulseSettings s = target.settings();
                    return s != null ? s.getSlowQueryThresholdMs() : 100L;
                },
                () -> {
                    TraceProvider tp = traceProviderProvider.getIfAvailable();
                    TraceContext tc = tp != null ? tp.currentContext() : null;
                    String requestId = RequestScope.current();
                    if (requestId == null && tc != null) {
                        requestId = tc.requestId();
                    }
                    return new JdbcQueryEventMapper.TraceContextInfo(
                            tc != null ? tc.traceId() : null,
                            tc != null ? tc.spanId() : null,
                            null,
                            requestId
                    );
                },
                () -> {
                    MutableRepositoryMethodResolver resolver = resolverProvider.getIfAvailable();
                    if (resolver == null) {
                        return null;
                    }
                    var info = resolver.resolve("");
                    return info == null ? null : new QueryRepositoryInfo(info.repositoryClass(), info.methodName());
                },
                databaseInfo::get,
                JdbcDatasourceProxyBeanProcessor::currentTransactionName,
                target.detector()
        );
    }

    private static String currentTransactionName() {
        try {
            return TransactionSynchronizationManager.getCurrentTransactionName();
        } catch (Throwable t) { // spring-tx not on the classpath
            return null;
        }
    }
}