package com.github.andreytondo.oidcsuite.cognito.deployment;

import com.github.andreytondo.oidcsuite.cognito.CognitoProvider;
import com.github.andreytondo.oidcsuite.core.deployment.DevProviderBuildItem;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class CognitoProcessor {

    private static final String FEATURE = "oidc-suite-cognito";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem provider() {
        return AdditionalBeanBuildItem.unremovableOf(CognitoProvider.class);
    }

    @BuildStep
    DevProviderBuildItem devProvider() {
        return new DevProviderBuildItem(CognitoProvider.ID, "quarkus.oidc-suite.providers.cognito", MockProfile.COGNITO);
    }
}
