package com.bowerzlabs.kraftpulse.springboot.metadata;

import com.bowerzlabs.kraftpulse.shared.response.ApplicationDetails;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.SpringBootVersion;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ApplicationDetailsProvider implements EnvironmentAware {

    private Environment environment;

    @Override
    public void setEnvironment(@NonNull Environment environment) {
        this.environment = environment;
    }

    public ApplicationDetails getDetails(String kraftPulseVersion) {
        String appName = environment.getProperty("spring.application.name", "application");

        String appVersion = environment.getProperty(
                "spring.application.version",
                ApplicationDetailsProvider.class
                        .getPackage()
                        .getImplementationVersion()
        );

        String[] profiles = environment.getActiveProfiles();
        List<String> activeProfilesList = profiles.length > 0 ? List.of(profiles) : List.of();

        Runtime runtime = Runtime.getRuntime();
        long mb = 1024 * 1024;

        return new ApplicationDetails(
                appName,
                appVersion != null ? appVersion : "unknown",
                System.getProperty("java.version"),
                System.getProperty("java.vendor"),
                SpringBootVersion.getVersion(),
                System.getProperty("os.name"),
                System.getProperty("os.arch"),
                activeProfilesList,
                kraftPulseVersion,
                runtime.maxMemory() / mb,
                runtime.totalMemory() / mb,
                runtime.freeMemory() / mb
        );
    }
}