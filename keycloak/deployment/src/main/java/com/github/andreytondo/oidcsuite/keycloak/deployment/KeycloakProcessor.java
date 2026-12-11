package com.github.andreytondo.oidcsuite.keycloak.deployment;

import com.github.andreytondo.oidcsuite.core.deployment.DevProviderBuildItem;
import com.github.andreytondo.oidcsuite.keycloak.KeycloakProvider;
import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class KeycloakProcessor {

    private static final String FEATURE = "oidc-suite-keycloak";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem provider() {
        return AdditionalBeanBuildItem.unremovableOf(KeycloakProvider.class);
    }

    @BuildStep
    DevProviderBuildItem devProvider() {
        return new DevProviderBuildItem(KeycloakProvider.ID, "quarkus.oidc-suite.providers.keycloak",
                MockProfile.KEYCLOAK);
    }
}
