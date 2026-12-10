package com.github.andreytondo.oidcsuite.google.deployment;

import com.github.andreytondo.oidcsuite.core.deployment.DevProviderBuildItem;
import com.github.andreytondo.oidcsuite.google.GoogleProvider;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class GoogleProcessor {

    private static final String FEATURE = "oidc-suite-google";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem provider() {
        return AdditionalBeanBuildItem.unremovableOf(GoogleProvider.class);
    }

    @BuildStep
    DevProviderBuildItem devProvider() {
        return new DevProviderBuildItem(GoogleProvider.ID, "quarkus.oidc-suite.providers.google", MockProfile.GOOGLE);
    }
}
