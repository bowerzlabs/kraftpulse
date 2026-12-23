package com.bowerzlabs.kraftpulse.springboot.resources;

import com.bowerzlabs.kraftpulse.shared.model.JvmSample;

/**
 * Receives every JVM sample. Declare more beans of this type (for example one that persists to
 * the default store) and the sampler feeds all of them.
 */
@FunctionalInterface
public interface JvmSampleSink {

    void accept(JvmSample sample);
}