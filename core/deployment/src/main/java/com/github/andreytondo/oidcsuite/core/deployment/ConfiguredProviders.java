package com.github.andreytondo.oidcsuite.core.deployment;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;

import com.github.andreytondo.oidcsuite.mock.MockProfile;

/** Reads, at build time, which providers the application configures and what they still lack. */
final class ConfiguredProviders {

    private static final String GENERIC_PREFIX = "quarkus.oidc-suite.providers.";

    record Provider(String id, String configPrefix, MockProfile profile, boolean needsDevService,
            Function<String, Map<String, String>> extraProperties) {

        String property(String name) {
            return configPrefix + "." + name;
        }
    }

    private ConfiguredProviders() {
    }

    static Map<String, Provider> read(List<DevProviderBuildItem> dedicated) {
        Config config = ConfigProvider.getConfig();
        Map<String, Provider> providers = new LinkedHashMap<>();
        dedicated.forEach(item -> providers.put(item.id(),
                provider(config, item.id(), item.configPrefix(), item.profile(), item.extraProperties())));
        for (String id : genericIds(config)) {
            providers.putIfAbsent(id,
                    provider(config, id, GENERIC_PREFIX + id, id.equals("govbr") ? MockProfile.GOVBR : MockProfile.GOOGLE,
                            issuer -> Map.of()));
        }
        return providers;
    }

    private static Provider provider(Config config, String id, String prefix, MockProfile profile,
            Function<String, Map<String, String>> extraProperties) {
        boolean hasEndpoint = config.getOptionalValue(prefix + ".client-id", String.class).isPresent()
                || config.getOptionalValue(prefix + ".auth-server-url", String.class).isPresent();
        boolean enabled = config.getOptionalValue(prefix + ".enabled", Boolean.class).orElse(true);
        return new Provider(id, prefix, profile, enabled && !hasEndpoint, extraProperties);
    }

    private static Set<String> genericIds(Config config) {
        Set<String> ids = new TreeSet<>();
        for (String name : config.getPropertyNames()) {
            if (name.startsWith(GENERIC_PREFIX)) {
                ids.add(idIn(name.substring(GENERIC_PREFIX.length())));
            }
        }
        return ids;
    }

    private static String idIn(String remainder) {
        if (remainder.startsWith("\"")) {
            return remainder.substring(1, remainder.indexOf('"', 1));
        }
        int dot = remainder.indexOf('.');
        return dot < 0 ? remainder : remainder.substring(0, dot);
    }
}
