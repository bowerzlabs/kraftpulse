package com.bowerzlabs.kraftpulse.springboot.module;

import com.bowerzlabs.kraftpulse.springboot.config.KraftPulseProperties.ModuleProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.bind.BindHandler;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.bind.handler.NoUnboundElementsBindHandler;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.boot.env.PropertySourceLoader;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds module config files under the scanned packages and binds each package's files to one
 * {@link ModuleProperties}. The file's package becomes the module's base-package; the module name
 * defaults to that package's last segment.
 *
 * <p>Accepted file names (if several exist in one package they are layered, later wins):
 * {@code kraftpulse-module.yml}, {@code kraftpulse-module.yaml}, {@code kraftpulse-module.properties}.
 *
 * <p>Layering per module, highest priority first:
 * <ol>
 *   <li>{@code kraftpulse.modules.<name>.*} in the Environment (root config, env vars, -D flags)</li>
 *   <li>the module's own file(s)</li>
 * </ol>
 * Root-level defaults are applied afterwards by {@link ModuleSettings}.
 */
public final class KraftPulseModuleConfigLoader {

    public static final String FILE = "kraftpulse-module.yml";
    public static final List<String> FILES =
            List.of("kraftpulse-module.yml", "kraftpulse-module.yaml", "kraftpulse-module.properties");

    private static final String PREFIX = "kraftpulse";
    private static final Logger LOG = LoggerFactory.getLogger(KraftPulseModuleConfigLoader.class);

    private KraftPulseModuleConfigLoader() {
    }

    public static Map<String, ModuleProperties> load(Environment env,
                                                     ResourcePatternResolver resolver,
                                                     Collection<String> rootPackages) {
        LOG.info("KraftPulse scanning for {} under packages {}", FILES, rootPackages);

        Map<String, List<Resource>> byPackage = discover(resolver, rootPackages);
        if (byPackage.isEmpty()) {
            LOG.info("KraftPulse found no module files. They must live in a package under {} "
                    + "(add more with kraftpulse.scan-packages).", rootPackages);
        }

        Map<String, ModuleProperties> out = new LinkedHashMap<>();
        Map<String, String> packageByName = new LinkedHashMap<>();

        byPackage.forEach((basePackage, resources) -> {
            ModuleProperties module = new ModuleProperties();
            for (Resource res : resources) {
                LOG.info("KraftPulse found module file {} (package {})", res, basePackage);
                bindFile(env, res, module);
            }

            module.setBasePackage(basePackage);
            String name = module.getName() != null && !module.getName().isBlank()
                    ? module.getName()
                    : basePackage.substring(basePackage.lastIndexOf('.') + 1);

            // ops overrides win, and only for keys that are actually set
            Binder.get(env).bind(PREFIX + ".modules." + name, Bindable.ofInstance(module));

            String previous = packageByName.putIfAbsent(name, basePackage);
            if (previous != null) {
                throw new IllegalStateException("Duplicate KraftPulse module '" + name + "' ("
                        + previous + " and " + basePackage
                        + "). Set 'kraftpulse.name' in one of the module files.");
            }
            out.put(name, module);
        });
        return out;
    }

    /** package -> its module files, in the order of {@link #FILES}. Overlapping roots are de-duplicated. */
    private static Map<String, List<Resource>> discover(ResourcePatternResolver resolver,
                                                        Collection<String> rootPackages) {
        Map<String, List<Resource>> byPackage = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();

        for (String root : new LinkedHashSet<>(rootPackages)) {
            String rootPath = root.replace('.', '/');
            for (String file : FILES) {
                Resource[] found;
                try {
                    found = resolver.getResources("classpath*:" + rootPath + "/**/" + file);
                } catch (IOException e) {
                    throw new UncheckedIOException("Scanning for " + file + " failed", e);
                }
                for (Resource res : found) {
                    String uri = uriOf(res);
                    if (seen.add(uri)) {
                        byPackage.computeIfAbsent(packageOf(uri, rootPath), p -> new ArrayList<>()).add(res);
                    }
                }
            }
        }
        return byPackage;
    }

    private static void bindFile(Environment env, Resource res, ModuleProperties module) {
        try {
            PropertySourceLoader loader = loaderFor(res);
            List<PropertySource<?>> sources = loader.load("kraftpulse-module:" + uriOf(res), res);
            Binder binder = new Binder(
                    ConfigurationPropertySources.from(sources),
                    new PropertySourcesPlaceholdersResolver(env));
            // fail on unknown keys under 'kraftpulse' so typos surface at startup
            binder.bind(PREFIX, Bindable.ofInstance(module),
                    new NoUnboundElementsBindHandler(BindHandler.DEFAULT));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + res, e);
        }
    }

    private static PropertySourceLoader loaderFor(Resource res) {
        String name = res.getFilename();
        return name != null && name.endsWith(".properties")
                ? new PropertiesPropertySourceLoader()
                : new YamlPropertySourceLoader();
    }

    private static String uriOf(Resource res) {
        try {
            return res.getURI().toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** .../com/acme/shop/billing/kraftpulse-module.yml -> com.acme.shop.billing */
    private static String packageOf(String uri, String rootPath) {
        int i = uri.indexOf("/" + rootPath + "/");
        if (i < 0) {
            throw new IllegalStateException("Cannot derive package from " + uri);
        }
        String path = uri.substring(i + 1, uri.lastIndexOf('/'));
        return path.replace('/', '.');
    }
}