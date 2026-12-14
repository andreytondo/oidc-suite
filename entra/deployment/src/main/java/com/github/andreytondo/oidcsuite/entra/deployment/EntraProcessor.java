package com.github.andreytondo.oidcsuite.entra.deployment;

import com.github.andreytondo.oidcsuite.core.deployment.DevProviderBuildItem;
import com.github.andreytondo.oidcsuite.entra.EntraProvider;
import com.github.andreytondo.oidcsuite.entra.GraphClient;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class EntraProcessor {

    private static final String FEATURE = "oidc-suite-entra";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem provider() {
        return AdditionalBeanBuildItem.builder().setUnremovable().addBeanClasses(EntraProvider.class, GraphClient.class)
                .build();
    }

    @BuildStep
    DevProviderBuildItem devProvider() {
        return new DevProviderBuildItem(EntraProvider.ID, "quarkus.oidc-suite.providers.entra", MockProfile.ENTRA);
    }
}
