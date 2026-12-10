package com.github.andreytondo.oidcsuite.core.deployment;

import java.util.Map;
import java.util.function.Function;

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
    private final Function<String, Map<String, String>> extraProperties;

    public DevProviderBuildItem(String id, String configPrefix, MockProfile profile) {
        this(id, configPrefix, profile, issuer -> Map.of());
    }

    /**
     * @param extraProperties provider-specific properties to set, given the issuer of the fake provider
     */
    public DevProviderBuildItem(String id, String configPrefix, MockProfile profile,
            Function<String, Map<String, String>> extraProperties) {
        this.id = id;
        this.configPrefix = configPrefix;
        this.profile = profile;
        this.extraProperties = extraProperties;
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

    Function<String, Map<String, String>> extraProperties() {
        return extraProperties;
    }
}
