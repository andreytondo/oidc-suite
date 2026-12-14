package com.github.andreytondo.oidcsuite.okta.deployment;

import com.github.andreytondo.oidcsuite.core.deployment.DevProviderBuildItem;
import com.github.andreytondo.oidcsuite.mock.MockProfile;
import com.github.andreytondo.oidcsuite.okta.OktaProvider;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class OktaProcessor {

    private static final String FEATURE = "oidc-suite-okta";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem provider() {
        return AdditionalBeanBuildItem.unremovableOf(OktaProvider.class);
    }

    @BuildStep
    DevProviderBuildItem devProvider() {
        return new DevProviderBuildItem(OktaProvider.ID, "quarkus.oidc-suite.providers.okta", MockProfile.OKTA);
    }
}
