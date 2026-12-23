
package com.bowerzlabs.kraftpulse.springboot.telemetry;

import com.bowerzlabs.kraftpulse.core.trace.TraceResolver;
import io.opentelemetry.api.OpenTelemetry;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class KraftPulseTelemetryConfiguration {

    /**
     * Use a no-op implementation when the host application
     * does not provide an OpenTelemetry instance.
     */
    @Bean
    @ConditionalOnMissingBean(OpenTelemetry.class)
    public OpenTelemetry kraftPulseOpenTelemetry() {
        return OpenTelemetry.noop();
    }

    @Bean
    @ConditionalOnMissingBean
    public TraceResolver kraftPulseTraceResolver(
            OpenTelemetry openTelemetry
    ) {
        return new TraceResolver(openTelemetry);
    }

    @Bean
    @ConditionalOnMissingBean
    public KraftPulseTelemetry kraftPulseTelemetry(
            TraceResolver traceResolver
    ) {
        return new KraftPulseTelemetry(traceResolver);
    }
}
