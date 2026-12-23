//package com.bowerzlabs.kraftpulse.springboot.config;
//
//import com.bowerzlabs.kraftpulse.core.KraftPulseEntry;
//import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
//import com.bowerzlabs.kraftpulse.core.trace.OtelTraceProvider;
//import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
//import com.bowerzlabs.kraftpulse.shared.config.StorageSettings;
//import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
//import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
//import com.bowerzlabs.kraftpulse.springboot.aop.repository.MutableRepositoryMethodResolver;
//import com.bowerzlabs.kraftpulse.springboot.aop.repository.RepositoryInterceptorPostProcessor;
//import com.bowerzlabs.kraftpulse.springboot.aop.scheduled.BackgroundJobCaptureAspect;
//import com.bowerzlabs.kraftpulse.springboot.aop.scheduled.JobCaptureSupport;
//import com.bowerzlabs.kraftpulse.springboot.aop.scheduled.ScheduledJobCaptureAspect;
//import com.bowerzlabs.kraftpulse.springboot.database.jdbc.JdbcDatasourceProxyBeanProcessor;
//import com.bowerzlabs.kraftpulse.springboot.exception.KraftPulseExceptionCaptureResolver;
//import com.bowerzlabs.kraftpulse.springboot.metadata.ApplicationDetailsProvider;
//import com.bowerzlabs.kraftpulse.springboot.request.HttpRequestCaptureFilter;
//import com.bowerzlabs.kraftpulse.springboot.request.InboundHttpRequestEventBuilder;
//import com.bowerzlabs.kraftpulse.springboot.sqlite.KraftPulseSqliteAutoConfiguration;
//import com.bowerzlabs.kraftpulse.springboot.web.dashboard.KraftPulseDashboardController;
//import com.bowerzlabs.kraftpulse.springboot.web.exceptions.KraftPulseExceptionsController;
//import com.bowerzlabs.kraftpulse.springboot.web.outbound.KraftPulseOutboundController;
//import com.bowerzlabs.kraftpulse.springboot.web.queries.KraftPulseQueriesController;
//import com.bowerzlabs.kraftpulse.springboot.web.requests.KraftPulseInboundRequestsController;
//import com.bowerzlabs.kraftpulse.springboot.web.scheduled.KraftPulseScheduledJobsController;
//import io.opentelemetry.api.GlobalOpenTelemetry;
//import io.opentelemetry.api.OpenTelemetry;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.factory.ObjectProvider;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.autoconfigure.AutoConfiguration;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.boot.context.properties.EnableConfigurationProperties;
//import org.springframework.boot.web.servlet.FilterRegistrationBean;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.context.annotation.Import;
//import org.springframework.core.Ordered;
//import org.springframework.core.env.Environment;
//
//@AutoConfiguration
//@EnableConfigurationProperties(KraftPulseProperties.class)
//@ConditionalOnProperty(prefix = "kraftpulse", name = {"enabled"}, havingValue = "true", matchIfMissing = true)
//@Import({
//        KraftPulseWebConfiguration.class,
//        KraftPulseDashboardController.class,
//        KraftPulseInboundRequestsController.class,
//        KraftPulseOutboundController.class,
//        KraftPulseInboundRequestsController.class,
//        KraftPulseScheduledJobsController.class,
//        KraftPulseExceptionsController.class,
//        KraftPulseQueriesController.class,
//        KraftPulseSqliteAutoConfiguration.class,
//        KraftPulseOutboundCaptureAutoConfiguration.class
//        // NOTE: JdbcDatasourceProxyBeanProcessor is NOT imported here; it is a static @Bean below.
//})
//public class KraftPulseAutoConfiguration {
//
//    private static final Logger LOG = LoggerFactory.getLogger(KraftPulseAutoConfiguration.class);
//    private static final String DEFAULT_DB = new StorageSettings.Sqlite().filePath();
//
//    private final KraftPulseProperties properties;
//    private final String appName;
//
//    public KraftPulseAutoConfiguration(KraftPulseProperties properties, Environment environment) {
//        this.properties = properties;
//
//        String springName = environment.getProperty("spring.application.name");
//        boolean hasName = springName != null && !springName.isBlank();
//        this.appName = hasName ? springName : "kraftpulse";
//
//        // Path rule: explicit file-path > spring.application.name > default from StorageSettings
//        var storage = properties.getStorageProperties();
//        if ("sqlite".equalsIgnoreCase(storage.getType())
//                && (storage.getFilePath() == null || storage.getFilePath().isBlank())) {
//            storage.setFilePath(hasName
//                    ? "./" + springName.toLowerCase().replaceAll("[^a-z0-9_-]", "-") + "-data.db"
//                    : DEFAULT_DB);
//        }
//        LOG.info("KraftPulse initialized: app={}, storage type={}, path={}",
//                appName, storage.getType(), storage.getFilePath());
//    }
//
//    @Bean
//    public KraftPulseCaptureService kraftPulseCaptureService() {
//        return KraftPulseEntry.start(properties);
//    }
//
////    @Bean
////    @ConditionalOnMissingBean(TraceProvider.class)
////    public TraceProvider traceProvider(ObjectProvider<OpenTelemetry> openTelemetry) {
////        OpenTelemetry otel = openTelemetry.getIfAvailable();
////        if (otel == null) {
////            try {
////                otel = GlobalOpenTelemetry.get();
////            } catch (IllegalStateException e) {
////                otel = OpenTelemetry.noop();
////            }
////        }
////        return new OtelTraceProvider(otel);
////    }
//
//    @Bean
//    @ConditionalOnMissingBean(TraceProvider.class)
//    public TraceProvider traceProvider(ObjectProvider<OpenTelemetry> openTelemetry) {
//        OpenTelemetry otel = openTelemetry.getIfAvailable();
//        if (otel == null) {
//            try {
//                otel = GlobalOpenTelemetry.get();
//            } catch (RuntimeException e) {
//                otel = OpenTelemetry.noop();
//            }
//        }
//        return new OtelTraceProvider(otel);
//    }
//
//    @Bean
//    public InboundHttpRequestEventBuilder requestEventBuilder(TraceProvider traceProvider) {
//        return new InboundHttpRequestEventBuilder(appName, traceProvider);
//    }
//
//    @Bean
//    public NPlusOneDetector nPlusOneDetector() {
//        return new NPlusOneDetector(properties.getNPlusOneThreshold());
//    }
//
//    @Bean
//    public MutableRepositoryMethodResolver mutableRepositoryMethodResolver() {
//        return new MutableRepositoryMethodResolver();
//    }
//
//
//    /** Static: BeanPostProcessors must not force early creation of this configuration class. */
//    @Bean
//    public static JdbcDatasourceProxyBeanProcessor jdbcDatasourceProxyBeanProcessor(
//            ObjectProvider<KraftPulseCaptureService> captureServices,
//            ObjectProvider<MutableRepositoryMethodResolver> resolver,
//            ObjectProvider<KraftPulseProperties> props,
//            ObjectProvider<TraceProvider> traceProvider,
//            ObjectProvider<NPlusOneDetector> detector,
//            Environment environment
//    ) {
//        return new JdbcDatasourceProxyBeanProcessor(
//                captureServices, resolver, props, traceProvider, detector,
//                environment.getProperty("spring.application.name", "kraftpulse"));
//    }
//
//    @Configuration(proxyBeanMethods = false)
//    @ConditionalOnClass(name = "org.springframework.data.repository.Repository")
//    static class RepositoryCaptureConfiguration {
//
//        @Bean
//        public static RepositoryInterceptorPostProcessor repositoryInterceptorPostProcessor(
//                ObjectProvider<MutableRepositoryMethodResolver> resolver) {
//            return new RepositoryInterceptorPostProcessor(resolver);
//        }
//    }
//
//    @Bean
//    @ConditionalOnMissingBean
//    public JobCaptureSupport jobCaptureSupport(
//            KraftPulseCaptureService captureService,
//            TraceProvider traceProvider,
//            @Value("${spring.application.name:application}") String applicationName
//    ) {
//        return new JobCaptureSupport(captureService, traceProvider, applicationName);
//    }
//
//    @Bean
//    @ConditionalOnMissingBean
//    public ScheduledJobCaptureAspect scheduledJobCaptureAspect(JobCaptureSupport jobCaptureSupport) {
//        return new ScheduledJobCaptureAspect(jobCaptureSupport);
//    }
//
//    @Bean
//    @ConditionalOnMissingBean
//    public BackgroundJobCaptureAspect backgroundJobCaptureAspect(JobCaptureSupport jobCaptureSupport) {
//        return new BackgroundJobCaptureAspect(jobCaptureSupport);
//    }
//
//    @Bean
//    @ConditionalOnMissingBean
//    public KraftPulseExceptionCaptureResolver kraftPulseExceptionCaptureResolver(KraftPulseCaptureService captureService) {
//        return new KraftPulseExceptionCaptureResolver(captureService, null, appName);
//    }
//
//    @Bean
//    public ApplicationDetailsProvider applicationDetailsProvider() {
//        return new ApplicationDetailsProvider();
//    }
//
//    @Bean
//    public FilterRegistrationBean<HttpRequestCaptureFilter> httpRequestCaptureFilter(
//            KraftPulseCaptureService captureService,
//            InboundHttpRequestEventBuilder requestEventBuilder,
//            TraceProvider traceProvider,
//            NPlusOneDetector detector
//    ) {
//        HttpRequestCaptureFilter filter = new HttpRequestCaptureFilter(
//                captureService, requestEventBuilder, traceProvider, detector,
//                properties.getDashboardPath(), appName);
//        FilterRegistrationBean<HttpRequestCaptureFilter> reg = new FilterRegistrationBean<>(filter);
//        reg.addUrlPatterns("/*");
//        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 100);
//        return reg;
//    }
//}

package com.bowerzlabs.kraftpulse.springboot.config;

import com.bowerzlabs.kraftpulse.core.KraftPulseEntry;
import com.bowerzlabs.kraftpulse.core.capture.KraftPulseCaptureService;
import com.bowerzlabs.kraftpulse.core.trace.OtelTraceProvider;
import com.bowerzlabs.kraftpulse.core.trace.TraceProvider;
import com.bowerzlabs.kraftpulse.shared.config.KraftPulseSettings;
import com.bowerzlabs.kraftpulse.shared.config.StorageSettings;
import com.bowerzlabs.kraftpulse.shared.enrichment.NPlusOneDetector;
import com.bowerzlabs.kraftpulse.shared.store.JvmSampleRepository;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.springboot.aop.repository.MutableRepositoryMethodResolver;
import com.bowerzlabs.kraftpulse.springboot.aop.repository.RepositoryInterceptorPostProcessor;
import com.bowerzlabs.kraftpulse.springboot.aop.scheduled.BackgroundJobCaptureAspect;
import com.bowerzlabs.kraftpulse.springboot.aop.scheduled.JobCaptureSupport;
import com.bowerzlabs.kraftpulse.springboot.aop.scheduled.ScheduledJobCaptureAspect;
import com.bowerzlabs.kraftpulse.springboot.cache.CacheCaptureBeanPostProcessor;
import com.bowerzlabs.kraftpulse.springboot.cache.CacheCaptureRecorder;
import com.bowerzlabs.kraftpulse.springboot.cache.CacheEventSink;
import com.bowerzlabs.kraftpulse.springboot.cache.InMemoryCacheEventBuffer;
import com.bowerzlabs.kraftpulse.springboot.database.jdbc.JdbcDatasourceProxyBeanProcessor;
import com.bowerzlabs.kraftpulse.springboot.exception.KraftPulseExceptionCaptureResolver;
import com.bowerzlabs.kraftpulse.springboot.metadata.ApplicationDetailsProvider;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseModuleConfigLoader;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseModuleRegistry;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseRoutingEventStore;
import com.bowerzlabs.kraftpulse.springboot.module.KraftPulseStoreSelector;
import com.bowerzlabs.kraftpulse.springboot.module.ModuleSettings;
import com.bowerzlabs.kraftpulse.springboot.request.HttpRequestCaptureFilter;
import com.bowerzlabs.kraftpulse.springboot.request.InboundHttpRequestEventBuilder;
import com.bowerzlabs.kraftpulse.springboot.resources.InMemoryJvmSampleBuffer;
import com.bowerzlabs.kraftpulse.springboot.resources.JvmMetricsReader;
import com.bowerzlabs.kraftpulse.springboot.resources.JvmSampleSink;
import com.bowerzlabs.kraftpulse.springboot.resources.KraftPulseJvmSampler;
import com.bowerzlabs.kraftpulse.springboot.resources.PersistingJvmSampleSink;
import com.bowerzlabs.kraftpulse.springboot.resources.RequestResourceProbe;
import com.bowerzlabs.kraftpulse.springboot.sqlite.KraftPulseSqliteAutoConfiguration;
import com.bowerzlabs.kraftpulse.springboot.web.cache.KraftPulseCacheController;
import com.bowerzlabs.kraftpulse.springboot.web.dashboard.KraftPulseDashboardController;
import com.bowerzlabs.kraftpulse.springboot.web.exceptions.KraftPulseExceptionsController;
import com.bowerzlabs.kraftpulse.springboot.web.jvm.KraftPulseJvmController;
import com.bowerzlabs.kraftpulse.springboot.web.modules.KraftPulseModulesController;
import com.bowerzlabs.kraftpulse.springboot.web.outbound.KraftPulseOutboundController;
import com.bowerzlabs.kraftpulse.springboot.web.queries.KraftPulseQueriesController;
import com.bowerzlabs.kraftpulse.springboot.web.requests.KraftPulseInboundRequestsController;
import com.bowerzlabs.kraftpulse.springboot.web.scheduled.KraftPulseScheduledJobsController;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.env.Environment;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@AutoConfiguration
@EnableConfigurationProperties(KraftPulseProperties.class)
@ConditionalOnProperty(prefix = "kraftpulse", name = {"enabled"}, havingValue = "true", matchIfMissing = true)
@Import({
        KraftPulseWebConfiguration.class,
        KraftPulseDashboardController.class,
        KraftPulseInboundRequestsController.class,
        KraftPulseOutboundController.class,
        KraftPulseScheduledJobsController.class,
        KraftPulseExceptionsController.class,
        KraftPulseQueriesController.class,
        KraftPulseModulesController.class,
        KraftPulseJvmController.class,
        KraftPulseCacheController.class,
        KraftPulseSqliteAutoConfiguration.class,
        KraftPulseOutboundCaptureAutoConfiguration.class
        // NOTE: JdbcDatasourceProxyBeanProcessor is NOT imported here; it is a static @Bean below.
})
public class KraftPulseAutoConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(KraftPulseAutoConfiguration.class);
    private static final String DEFAULT_DB = new StorageSettings.Sqlite().filePath();

    private final KraftPulseProperties properties;
    private final String appName;

    public KraftPulseAutoConfiguration(KraftPulseProperties properties, Environment environment) {
        this.properties = properties;

        String springName = environment.getProperty("spring.application.name");
        boolean hasName = springName != null && !springName.isBlank();
        this.appName = hasName ? springName : "kraftpulse";

        // Path rule: explicit file-path > spring.application.name > default from StorageSettings
        var storage = properties.getStorageProperties();
        if ("sqlite".equalsIgnoreCase(storage.getType())
                && (storage.getFilePath() == null || storage.getFilePath().isBlank())) {
            storage.setFilePath(hasName
                    ? "./" + springName.toLowerCase().replaceAll("[^a-z0-9_-]", "-") + "-data.db"
                    : DEFAULT_DB);
        }
        LOG.info("KraftPulse initialized: app={}, storage type={}, path={}",
                appName, storage.getType(), storage.getFilePath());
    }

    // ------------------------------------------------------------------------------------
    // Core: default instance + per-module instances
    // ------------------------------------------------------------------------------------

    /** The default instance. Handles everything that doesn't belong to a declared module. */
    @Bean
    public KraftPulseCaptureService kraftPulseCaptureService() {
        return KraftPulseEntry.start(properties);
    }

    /**
     * Discovers modules (kraftpulse-module.yml files plus kraftpulse.modules.* entries), starts one
     * capture service per enabled module and returns the registry used for routing.
     */
    @Bean
    public KraftPulseModuleRegistry kraftPulseModuleRegistry(
            KraftPulseCaptureService primary,
            NPlusOneDetector defaultDetector,
            Environment env,
            ResourcePatternResolver resolver,
            BeanFactory beanFactory) {

        Set<String> rootSet = new LinkedHashSet<>(AutoConfigurationPackages.has(beanFactory)
                ? AutoConfigurationPackages.get(beanFactory) : List.of());
        rootSet.addAll(componentScanPackages(beanFactory));
        rootSet.addAll(properties.getScanPackages());
        List<String> roots = List.copyOf(rootSet);

        // File-defined modules, with kraftpulse.modules.<name>.* overrides already applied
        Map<String, KraftPulseProperties.ModuleProperties> all =
                new LinkedHashMap<>(KraftPulseModuleConfigLoader.load(env, resolver, roots));

        // Modules defined only in the root config (no module file)
        properties.getModules().forEach(all::putIfAbsent);

        var fallback = new KraftPulseModuleRegistry.Module(
                "default", "", primary, properties, defaultDetector);

        List<KraftPulseModuleRegistry.Module> modules = new ArrayList<>();
        all.forEach((name, mp) -> {
            if (mp.getBasePackage() == null || mp.getBasePackage().isBlank()) {
                throw new IllegalStateException(
                        "kraftpulse.modules." + name + ".base-package is required "
                                + "(or put a " + KraftPulseModuleConfigLoader.FILE + " in the module's package)");
            }
            KraftPulseSettings settings = ModuleSettings.of(name, mp, properties, appName);
            KraftPulseCaptureService svc =
                    KraftPulseEntry.start(KraftPulseModuleRegistry.instanceId(name), settings);
            if (svc == null) {
                LOG.info("KraftPulse module '{}' is disabled", name);
                return;
            }
            modules.add(new KraftPulseModuleRegistry.Module(
                    name, mp.getBasePackage(), svc, settings,
                    new NPlusOneDetector(settings.getNPlusOneThreshold())));
            LOG.info("KraftPulse module '{}' started: package={}, storage={}",
                    name, mp.getBasePackage(), settings.getStorage());
        });
        LOG.info("KraftPulse modules active: {} (discovered {}, roots {})",
                modules.stream().map(KraftPulseModuleRegistry.Module::name).toList(), all.keySet(), roots);
        return new KraftPulseModuleRegistry(fallback, modules);
    }

    // ------------------------------------------------------------------------------------
    // Dashboard reads: route to the module selected for the request
    // ------------------------------------------------------------------------------------

    @Bean
    public KraftPulseStoreSelector kraftPulseStoreSelector(KraftPulseModuleRegistry registry) {
        return new KraftPulseStoreSelector(registry);
    }

    /**
     * Primary read store for the dashboard controllers: forwards each call to the store of the
     * module chosen via ?module= or the kraftpulse.module cookie, defaulting to the default instance.
     * destroyMethod is disabled because the module registry owns the stores' lifecycles.
     */
    @Bean(destroyMethod = "")
    @Primary
    public KraftPulseEventStore kraftPulseRoutingEventStore(KraftPulseStoreSelector selector) {
        return KraftPulseRoutingEventStore.create(selector);
    }

    /**
     * JVM resource monitoring on Micrometer's standard binders. The reader owns a private
     * registry, so this works without Actuator and leaves the host's own metrics untouched.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "io.micrometer.core.instrument.MeterRegistry")
    static class ResourceMetricsConfiguration {

        @Bean(destroyMethod = "close")
        public JvmMetricsReader kraftPulseJvmMetricsReader() {
            return new JvmMetricsReader();
        }

        @Bean
        public InMemoryJvmSampleBuffer kraftPulseJvmSampleBuffer(KraftPulseProperties properties) {
            return new InMemoryJvmSampleBuffer(properties.getResources().getBufferSize());
        }

        /** Persists samples when a repository exists (SQLite default store); the buffer above is the fallback. */
        @Bean
        public PersistingJvmSampleSink kraftPulseJvmSamplePersistence(
                ObjectProvider<JvmSampleRepository> repository, KraftPulseProperties properties) {
            return new PersistingJvmSampleSink(repository, properties.getResources().getRetention());
        }

        @Bean
        @ConditionalOnProperty(prefix = "kraftpulse.resources", name = "enabled", matchIfMissing = true)
        public KraftPulseJvmSampler kraftPulseJvmSampler(
                JvmMetricsReader reader,
                ObjectProvider<JvmSampleSink> sinks,
                KraftPulseProperties properties) {
            return new KraftPulseJvmSampler(
                    reader, sinks.orderedStream().toList(), properties.getResources().getSampleInterval());
        }

        @Bean
        @ConditionalOnProperty(prefix = "kraftpulse.resources", name = "per-request", matchIfMissing = true)
        public RequestResourceProbe kraftPulseRequestResourceProbe(JvmMetricsReader reader) {
            return new RequestResourceProbe(reader);
        }
    }

    /**
     * Cache event capture. Every CacheManager bean is wrapped, which covers each provider behind
     * Spring's cache abstraction (Redis, Caffeine, Ehcache, Hazelcast, JCache and others).
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.cache.CacheManager")
    @ConditionalOnProperty(prefix = "kraftpulse.cache", name = "enabled", matchIfMissing = true)
    static class CacheCaptureConfiguration {

        @Bean
        public InMemoryCacheEventBuffer kraftPulseCacheEventBuffer(KraftPulseProperties properties) {
            return new InMemoryCacheEventBuffer(properties.getCache().getBufferSize());
        }

        @Bean
        public CacheCaptureRecorder kraftPulseCacheCaptureRecorder(
                KraftPulseProperties properties,
                Environment environment,
                ObjectProvider<TraceProvider> traceProvider,
                ObjectProvider<CacheEventSink> sinks) {
            return new CacheCaptureRecorder(
                    environment.getProperty("spring.application.name", "kraftpulse"),
                    traceProvider.getIfAvailable(),
                    properties.getCache().getKeyMode(),
                    properties.getCache().getMaxKeyLength(),
                    sinks.orderedStream().toList());
        }

        /** Static: BeanPostProcessors must not force early creation of this configuration class. */
        @Bean
        public static CacheCaptureBeanPostProcessor kraftPulseCacheCaptureBeanPostProcessor(
                ObjectProvider<CacheCaptureRecorder> recorder) {
            return new CacheCaptureBeanPostProcessor(recorder);
        }
    }

    /**
     * Packages the application's main class component-scans, e.g.
     * {@code @SpringBootApplication(scanBasePackages = "com.acme")}. Boot's AutoConfigurationPackages
     * ignores that attribute and only holds the main class's own package.
     *
     * <p>Read from bean-definition metadata, never by asking the bean factory for annotated beans:
     * that call instantiates FactoryBeans (the entity manager factory among them) while the web
     * server is still starting, because this runs when the request filter is created.
     */
    private static Set<String> componentScanPackages(BeanFactory beanFactory) {
        Set<String> out = new LinkedHashSet<>();
        if (!(beanFactory instanceof ConfigurableListableBeanFactory factory)) {
            return out;
        }
        for (String name : factory.getBeanDefinitionNames()) {
            if (!(factory.getBeanDefinition(name) instanceof AnnotatedBeanDefinition definition)) {
                continue;
            }
            AnnotationMetadata metadata = definition.getMetadata();
            if (!metadata.hasAnnotation(SpringBootApplication.class.getName())) {
                continue;
            }
            MergedAnnotation<ComponentScan> scan = metadata.getAnnotations().get(ComponentScan.class);
            if (!scan.isPresent()) {
                continue;
            }
            Collections.addAll(out, scan.getStringArray("basePackages"));
            for (String className : scan.getStringArray("basePackageClasses")) {
                int dot = className.lastIndexOf('.');
                if (dot > 0) {
                    out.add(className.substring(0, dot));
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------------------------
    // Tracing and event building
    // ------------------------------------------------------------------------------------

    @Bean
    @ConditionalOnMissingBean(TraceProvider.class)
    public TraceProvider traceProvider(ObjectProvider<OpenTelemetry> openTelemetry) {
        OpenTelemetry otel = openTelemetry.getIfAvailable();
        if (otel == null) {
            try {
                otel = GlobalOpenTelemetry.get();
            } catch (RuntimeException e) {
                otel = OpenTelemetry.noop();
            }
        }
        return new OtelTraceProvider(otel);
    }

    @Bean
    public InboundHttpRequestEventBuilder requestEventBuilder(TraceProvider traceProvider) {
        return new InboundHttpRequestEventBuilder(appName, traceProvider);
    }

    @Bean
    public NPlusOneDetector nPlusOneDetector() {
        return new NPlusOneDetector(properties.getNPlusOneThreshold());
    }

    @Bean
    public MutableRepositoryMethodResolver mutableRepositoryMethodResolver() {
        return new MutableRepositoryMethodResolver();
    }

    // ------------------------------------------------------------------------------------
    // Capture points
    // ------------------------------------------------------------------------------------

    /** Static: BeanPostProcessors must not force early creation of this configuration class. */
    @Bean
    public static JdbcDatasourceProxyBeanProcessor jdbcDatasourceProxyBeanProcessor(
            ObjectProvider<KraftPulseCaptureService> captureServices,
            ObjectProvider<MutableRepositoryMethodResolver> resolver,
            ObjectProvider<KraftPulseProperties> props,
            ObjectProvider<TraceProvider> traceProvider,
            ObjectProvider<NPlusOneDetector> detector,
            ObjectProvider<KraftPulseModuleRegistry> registry,
            Environment environment
    ) {
        return new JdbcDatasourceProxyBeanProcessor(
                captureServices, resolver, props, traceProvider, detector, registry,
                environment.getProperty("spring.application.name", "kraftpulse"));
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.data.repository.Repository")
    static class RepositoryCaptureConfiguration {

        @Bean
        public static RepositoryInterceptorPostProcessor repositoryInterceptorPostProcessor(
                ObjectProvider<MutableRepositoryMethodResolver> resolver) {
            return new RepositoryInterceptorPostProcessor(resolver);
        }
    }

    @Bean
    @ConditionalOnMissingBean
    public JobCaptureSupport jobCaptureSupport(
            KraftPulseCaptureService captureService,
            TraceProvider traceProvider,
            @Value("${spring.application.name:application}") String applicationName
    ) {
        return new JobCaptureSupport(captureService, traceProvider, applicationName);
    }

    @Bean
    @ConditionalOnMissingBean
    public ScheduledJobCaptureAspect scheduledJobCaptureAspect(JobCaptureSupport jobCaptureSupport) {
        return new ScheduledJobCaptureAspect(jobCaptureSupport);
    }

    @Bean
    @ConditionalOnMissingBean
    public BackgroundJobCaptureAspect backgroundJobCaptureAspect(JobCaptureSupport jobCaptureSupport) {
        return new BackgroundJobCaptureAspect(jobCaptureSupport);
    }

    @Bean
    @ConditionalOnMissingBean
    public KraftPulseExceptionCaptureResolver kraftPulseExceptionCaptureResolver(KraftPulseCaptureService captureService) {
        return new KraftPulseExceptionCaptureResolver(captureService, null, appName);
    }

    @Bean
    public ApplicationDetailsProvider applicationDetailsProvider() {
        return new ApplicationDetailsProvider();
    }

    @Bean
    public FilterRegistrationBean<HttpRequestCaptureFilter> httpRequestCaptureFilter(
            KraftPulseCaptureService captureService,
            InboundHttpRequestEventBuilder requestEventBuilder,
            TraceProvider traceProvider,
            NPlusOneDetector detector,
            KraftPulseModuleRegistry registry,
            ObjectProvider<RequestResourceProbe> resourceProbe
    ) {
        HttpRequestCaptureFilter filter = new HttpRequestCaptureFilter(
                captureService, requestEventBuilder, traceProvider, detector,
                properties.getDashboardPath(), appName, registry, resourceProbe.getIfAvailable());
        FilterRegistrationBean<HttpRequestCaptureFilter> reg = new FilterRegistrationBean<>(filter);
        reg.addUrlPatterns("/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 100);
        return reg;
    }
}