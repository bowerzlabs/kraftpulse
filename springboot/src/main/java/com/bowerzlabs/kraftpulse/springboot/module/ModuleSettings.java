package com.bowerzlabs.kraftpulse.springboot.module;

import com.bowerzlabs.kraftpulse.shared.config.KraftPulseSettings;
import com.bowerzlabs.kraftpulse.shared.config.MaskingSettings;
import com.bowerzlabs.kraftpulse.shared.config.OutboundSettings;
import com.bowerzlabs.kraftpulse.shared.config.RetentionSettings;
import com.bowerzlabs.kraftpulse.shared.config.StorageSettings;
import com.bowerzlabs.kraftpulse.springboot.config.KraftPulseProperties;
import com.bowerzlabs.kraftpulse.springboot.config.KraftPulseProperties.ModuleProperties;
import com.bowerzlabs.kraftpulse.springboot.config.KraftPulseProperties.StorageProperties;

/**
 * Effective settings for one module: module value if set, otherwise the root value.
 * Storage is never inherited: a module without storage config gets its own SQLite file.
 */
public final class ModuleSettings implements KraftPulseSettings {

    private final KraftPulseProperties root;
    private final ModuleProperties module;
    private final StorageSettings storage;

    private ModuleSettings(KraftPulseProperties root, ModuleProperties module, StorageSettings storage) {
        this.root = root;
        this.module = module;
        this.storage = storage;
    }

    public static ModuleSettings of(String moduleName, ModuleProperties module,
                                    KraftPulseProperties root, String appName) {
        StorageProperties sp = module.getStorage() != null ? module.getStorage() : new StorageProperties();
        if ("sqlite".equalsIgnoreCase(sp.getType())
                && (sp.getFilePath() == null || sp.getFilePath().isBlank())) {
            sp.setFilePath("./" + slug(appName) + "-" + slug(moduleName) + "-data.db");
        }
        return new ModuleSettings(root, module, sp.toStorageSettings());
    }

    private static String slug(String s) {
        return s.toLowerCase().replaceAll("[^a-z0-9_-]", "-");
    }

    @Override
    public boolean isEnabled() {
        return root.isEnabled() && (module.getEnabled() == null || module.getEnabled());
    }

    @Override
    public long getSlowQueryThresholdMs() {
        return module.getSlowQueryThresholdMs() != null
                ? module.getSlowQueryThresholdMs() : root.getSlowQueryThresholdMs();
    }

    @Override
    public int getNPlusOneThreshold() {
        return module.getNPlusOneThreshold() != null
                ? module.getNPlusOneThreshold() : root.getNPlusOneThreshold();
    }

    @Override
    public StorageSettings getStorage() {
        return storage;
    }

    @Override
    public MaskingSettings getMasking() {
        return module.getMasking() != null ? module.getMasking() : root.getMasking();
    }

    @Override
    public RetentionSettings getRetention() {
        return module.getRetention() != null ? module.getRetention() : root.getRetention();
    }

    @Override
    public OutboundSettings getOutbound() {
        return root.getOutbound();
    }
}