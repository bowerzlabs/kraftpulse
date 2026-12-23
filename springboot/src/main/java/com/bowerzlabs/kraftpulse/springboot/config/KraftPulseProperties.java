package com.bowerzlabs.kraftpulse.springboot.config;

import com.bowerzlabs.kraftpulse.shared.config.*;
import com.bowerzlabs.kraftpulse.springboot.cache.CacheKeyMode;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "kraftpulse")
public class KraftPulseProperties implements KraftPulseSettings {

    private boolean enabled = true;
    private String dashboardPath = "/kraft/pulse";
    private long slowQueryThresholdMs = 500;
    private int nPlusOneThreshold = 10;

    private StorageProperties storage = new StorageProperties();
    private MaskingSettings masking = new MaskingSettings();
    private RetentionSettings retention = new RetentionSettings();
    private Outbound outbound = new Outbound();

    /**
     * Per-module overrides, keyed by module name. Modules are normally discovered from
     * {@code kraftpulse-module.yml} files inside module packages; entries here either
     * override those files (ops use) or define a module that has no file.
     */
    private Map<String, ModuleProperties> modules = new LinkedHashMap<>();

    /**
     * Extra packages to scan for module config files, in addition to the application's own
     * root package. Needed when modules live outside the main class's package tree.
     */
    private List<String> scanPackages = new ArrayList<>();

    private Resources resources = new Resources();

    private CacheCapture cache = new CacheCapture();

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getDashboardPath() {
        return dashboardPath;
    }

    public void setDashboardPath(String dashboardPath) {
        this.dashboardPath = dashboardPath;
    }

    @Override
    public long getSlowQueryThresholdMs() {
        return slowQueryThresholdMs;
    }

    public void setSlowQueryThresholdMs(long slowQueryThresholdMs) {
        this.slowQueryThresholdMs = slowQueryThresholdMs;
    }

    @Override
    public int getNPlusOneThreshold() {
        return nPlusOneThreshold;
    }

    public void setNPlusOneThreshold(int nPlusOneThreshold) {
        this.nPlusOneThreshold = nPlusOneThreshold;
    }

    @Override
    public StorageSettings getStorage() {
        return storage.toStorageSettings();
    }

    public StorageProperties getStorageProperties() {
        return storage;
    }

    public void setStorage(StorageProperties storage) {
        this.storage = storage;
    }

    @Override
    public MaskingSettings getMasking() {
        return masking;
    }

    public void setMasking(MaskingSettings masking) {
        this.masking = masking;
    }

    @Override
    public RetentionSettings getRetention() {
        return retention;
    }

    public void setRetention(RetentionSettings retention) {
        this.retention = retention;
    }

    @Override
    public OutboundSettings getOutbound() {
        return outbound.toSettings();
    }

    public Outbound getOutboundProperties() {
        return outbound;
    }

    public void setOutbound(Outbound outbound) {
        this.outbound = outbound;
    }

    public Map<String, ModuleProperties> getModules() {
        return modules;
    }

    public void setModules(Map<String, ModuleProperties> modules) {
        this.modules = modules;
    }

    public List<String> getScanPackages() {
        return scanPackages;
    }

    public void setScanPackages(List<String> scanPackages) {
        this.scanPackages = scanPackages;
    }

    public Resources getResources() {
        return resources;
    }

    public void setResources(Resources resources) {
        this.resources = resources;
    }

    public CacheCapture getCache() {
        return cache;
    }

    public void setCache(CacheCapture cache) {
        this.cache = cache;
    }

    // ------------------------------------------------------------------------------------
    // Module-level properties. Wrapper types: null means "inherit from the root config".
    // ------------------------------------------------------------------------------------

    public static class ModuleProperties {
        /** Optional. Defaults to the last segment of the package holding kraftpulse-module.yml. */
        private String name;
        /** Inferred from the file location; required only for modules declared in the root file. */
        private String basePackage;
        private Boolean enabled;
        private Long slowQueryThresholdMs;
        private Integer nPlusOneThreshold;
        /** null = a private per-module SQLite file (never shared with other modules). */
        private StorageProperties storage;
        private MaskingSettings masking;
        private RetentionSettings retention;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getBasePackage() {
            return basePackage;
        }

        public void setBasePackage(String basePackage) {
            this.basePackage = basePackage;
        }

        public Boolean getEnabled() {
            return enabled;
        }

        public void setEnabled(Boolean enabled) {
            this.enabled = enabled;
        }

        public Long getSlowQueryThresholdMs() {
            return slowQueryThresholdMs;
        }

        public void setSlowQueryThresholdMs(Long slowQueryThresholdMs) {
            this.slowQueryThresholdMs = slowQueryThresholdMs;
        }

        public Integer getNPlusOneThreshold() {
            return nPlusOneThreshold;
        }

        public void setNPlusOneThreshold(Integer nPlusOneThreshold) {
            this.nPlusOneThreshold = nPlusOneThreshold;
        }

        public StorageProperties getStorage() {
            return storage;
        }

        public void setStorage(StorageProperties storage) {
            this.storage = storage;
        }

        public MaskingSettings getMasking() {
            return masking;
        }

        public void setMasking(MaskingSettings masking) {
            this.masking = masking;
        }

        public RetentionSettings getRetention() {
            return retention;
        }

        public void setRetention(RetentionSettings retention) {
            this.retention = retention;
        }
    }

    /** Cache event capture (kraftpulse.cache.*): Redis, Caffeine, Ehcache and any other Spring Cache. */
    public static class CacheCapture {
        private boolean enabled = true;
        /** FULL stores the key (truncated), HASH a short hash of it, NONE never stores it. */
        private CacheKeyMode keyMode = CacheKeyMode.FULL;
        private int maxKeyLength = 120;
        /** Recent events kept in memory for the dashboard. */
        private int bufferSize = 2000;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public CacheKeyMode getKeyMode() {
            return keyMode;
        }

        public void setKeyMode(CacheKeyMode keyMode) {
            this.keyMode = keyMode;
        }

        public int getMaxKeyLength() {
            return maxKeyLength;
        }

        public void setMaxKeyLength(int maxKeyLength) {
            this.maxKeyLength = maxKeyLength;
        }

        public int getBufferSize() {
            return bufferSize;
        }

        public void setBufferSize(int bufferSize) {
            this.bufferSize = bufferSize;
        }
    }

    /** JVM resource monitoring (kraftpulse.resources.*). */
    public static class Resources {
        /** Take a JVM sample on an interval (heap, GC, threads, CPU, RSS). */
        private boolean enabled = true;
        /** Record allocated bytes, CPU time and GC overlap for each inbound request. */
        private boolean perRequest = true;
        private Duration sampleInterval = Duration.ofSeconds(15);
        /** In-memory samples kept for the dashboard; 5760 is 24h at 15s. */
        private int bufferSize = 5760;
        /** How long persisted samples are kept. */
        private Duration retention = Duration.ofDays(7);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isPerRequest() {
            return perRequest;
        }

        public void setPerRequest(boolean perRequest) {
            this.perRequest = perRequest;
        }

        public Duration getSampleInterval() {
            return sampleInterval;
        }

        public void setSampleInterval(Duration sampleInterval) {
            this.sampleInterval = sampleInterval;
        }

        public int getBufferSize() {
            return bufferSize;
        }

        public void setBufferSize(int bufferSize) {
            this.bufferSize = bufferSize;
        }

        public Duration getRetention() {
            return retention;
        }

        public void setRetention(Duration retention) {
            this.retention = retention;
        }
    }

    public static class Outbound {
        private boolean enabled = true;
        private boolean includeQuery = false;
        private List<String> ignoredHosts = new ArrayList<>();
        private List<String> maskedHeaders = new ArrayList<>();
        private int maxHeaderValueLength = 256;
        private int queueCapacity = 10_000;
        private int batchSize = 200;
        private long flushIntervalMs = 500;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isIncludeQuery() {
            return includeQuery;
        }

        public void setIncludeQuery(boolean includeQuery) {
            this.includeQuery = includeQuery;
        }

        public List<String> getIgnoredHosts() {
            return ignoredHosts;
        }

        public void setIgnoredHosts(List<String> ignoredHosts) {
            this.ignoredHosts = ignoredHosts;
        }

        public List<String> getMaskedHeaders() {
            return maskedHeaders;
        }

        public void setMaskedHeaders(List<String> maskedHeaders) {
            this.maskedHeaders = maskedHeaders;
        }

        public int getMaxHeaderValueLength() {
            return maxHeaderValueLength;
        }

        public void setMaxHeaderValueLength(int maxHeaderValueLength) {
            this.maxHeaderValueLength = maxHeaderValueLength;
        }

        public int getQueueCapacity() {
            return queueCapacity;
        }

        public void setQueueCapacity(int queueCapacity) {
            this.queueCapacity = queueCapacity;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }

        public long getFlushIntervalMs() {
            return flushIntervalMs;
        }

        public void setFlushIntervalMs(long flushIntervalMs) {
            this.flushIntervalMs = flushIntervalMs;
        }

        public OutboundSettings toSettings() {
            return new OutboundSettings(
                    enabled,
                    includeQuery,
                    ignoredHosts,
                    maskedHeaders,
                    maxHeaderValueLength,
                    queueCapacity,
                    batchSize,
                    flushIntervalMs
            );
        }
    }

    public static class StorageProperties {
        private String type = "sqlite";
        private String filePath;
        private String jdbcUrl;
        private String username;
        private String password;
        private String connectionUrl;
        private String database;
        private String apiKey;

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getFilePath() {
            return filePath;
        }

        public void setFilePath(String filePath) {
            this.filePath = filePath;
        }

        public String getJdbcUrl() {
            return jdbcUrl;
        }

        public void setJdbcUrl(String jdbcUrl) {
            this.jdbcUrl = jdbcUrl;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getConnectionUrl() {
            return connectionUrl;
        }

        public void setConnectionUrl(String connectionUrl) {
            this.connectionUrl = connectionUrl;
        }

        public String getDatabase() {
            return database;
        }

        public void setDatabase(String database) {
            this.database = database;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public StorageSettings toStorageSettings() {
            if ("jdbc".equalsIgnoreCase(type)) {
                return new StorageSettings.Jdbc(jdbcUrl, username, password);
            }
            if ("mongo".equalsIgnoreCase(type)) {
                return new StorageSettings.Mongo(connectionUrl, database);
            }
            if ("cloud".equalsIgnoreCase(type)) {
                return new StorageSettings.Cloud(connectionUrl, apiKey);
            }
            return new StorageSettings.Sqlite(filePath);
        }
    }
}