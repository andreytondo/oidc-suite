package com.github.andreytondo.oidcsuite.auth0.deployment;

import com.github.andreytondo.oidcsuite.auth0.Auth0Provider;
import com.github.andreytondo.oidcsuite.core.deployment.DevProviderBuildItem;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class Auth0Processor {

    private static final String FEATURE = "oidc-suite-auth0";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem provider() {
        return AdditionalBeanBuildItem.unremovableOf(Auth0Provider.class);
    }

    @BuildStep
    DevProviderBuildItem devProvider() {
        return new DevProviderBuildItem(Auth0Provider.ID, "quarkus.oidc-suite.providers.auth0", MockProfile.AUTH0);
    }
}
