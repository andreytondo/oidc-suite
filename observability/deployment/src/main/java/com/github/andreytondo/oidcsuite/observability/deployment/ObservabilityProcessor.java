package com.github.andreytondo.oidcsuite.observability.deployment;

import com.github.andreytondo.oidcsuite.observability.OidcSuiteMetrics;
import com.github.andreytondo.oidcsuite.observability.ProvidersHealthCheck;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.Capability;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

/** Each half is registered only if the application has the extension it plugs into. */
class ObservabilityProcessor {

    /** {@code Capability.METRICS} is deprecated; any metrics extension (Micrometer) provides this capability. */
    private static final String METRICS_CAPABILITY = "io.quarkus.metrics";
    private static final String FEATURE = "oidc-suite-observability";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    void metrics(Capabilities capabilities, BuildProducer<AdditionalBeanBuildItem> beans) {
        if (capabilities.isPresent(METRICS_CAPABILITY)) {
            beans.produce(AdditionalBeanBuildItem.unremovableOf(OidcSuiteMetrics.class));
        }
    }

    @BuildStep
    void health(Capabilities capabilities, BuildProducer<AdditionalBeanBuildItem> beans) {
        if (capabilities.isPresent(Capability.SMALLRYE_HEALTH)) {
            beans.produce(AdditionalBeanBuildItem.unremovableOf(ProvidersHealthCheck.class));
        }
    }
}
