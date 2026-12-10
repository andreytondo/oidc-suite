package com.github.andreytondo.oidcsuite.govbr.deployment;

import java.util.Map;

import com.github.andreytondo.oidcsuite.core.deployment.DevProviderBuildItem;
import com.github.andreytondo.oidcsuite.govbr.GovBrApi;
import com.github.andreytondo.oidcsuite.govbr.GovBrProvider;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class GovbrProcessor {

    private static final String FEATURE = "oidc-suite-govbr";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem provider() {
        return AdditionalBeanBuildItem.builder().setUnremovable().addBeanClasses(GovBrProvider.class, GovBrApi.class)
                .build();
    }

    @BuildStep
    DevProviderBuildItem devProvider() {
        return new DevProviderBuildItem(GovBrProvider.ID, "quarkus.oidc-suite.providers.govbr", MockProfile.GOVBR,
                issuer -> Map.of("quarkus.oidc-suite.govbr.api-url", issuer));
    }
}
