package com.github.andreytondo.oidcsuite.core.deployment;

import com.github.andreytondo.oidcsuite.mock.MockProfile;

import io.quarkus.builder.item.MultiBuildItem;

/**
 * Tells the dev services about a provider extension: the id of its provider, the prefix of its configuration
 * and the fake provider to start for it when it has no credentials.
 */
public final class DevProviderBuildItem extends MultiBuildItem {

    private final String id;
    private final String configPrefix;
    private final MockProfile profile;

    public DevProviderBuildItem(String id, String configPrefix, MockProfile profile) {
        this.id = id;
        this.configPrefix = configPrefix;
        this.profile = profile;
    }

    String id() {
        return id;
    }

    String configPrefix() {
        return configPrefix;
    }

    MockProfile profile() {
        return profile;
    }
}
