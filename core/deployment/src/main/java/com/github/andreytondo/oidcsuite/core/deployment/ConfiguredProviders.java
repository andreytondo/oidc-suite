package com.github.andreytondo.oidcsuite.core.deployment;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;

import com.github.andreytondo.oidcsuite.mock.MockProfile;

/** Reads, at build time, which providers the application configures and what they still lack. */
final class ConfiguredProviders {

    private static final String PREFIX = "quarkus.oidc-suite.providers.";

    record Provider(String id, boolean needsDevService) {

        MockProfile profile() {
            return id.equals("govbr") ? MockProfile.GOVBR : MockProfile.GOOGLE;
        }

        String property(String name) {
            return PREFIX + id + "." + name;
        }
    }

    private ConfiguredProviders() {
    }

    static Map<String, Provider> read() {
        Config config = ConfigProvider.getConfig();
        Set<String> ids = new TreeSet<>();
        for (String name : config.getPropertyNames()) {
            if (name.startsWith(PREFIX)) {
                ids.add(idIn(name.substring(PREFIX.length())));
            }
        }
        Map<String, Provider> providers = new LinkedHashMap<>();
        for (String id : ids) {
            boolean complete = config.getOptionalValue(PREFIX + id + ".client-id", String.class).isPresent()
                    || config.getOptionalValue(PREFIX + id + ".auth-server-url", String.class).isPresent();
            boolean enabled = config.getOptionalValue(PREFIX + id + ".enabled", Boolean.class).orElse(true);
            providers.put(id, new Provider(id, enabled && !complete));
        }
        return providers;
    }

    private static String idIn(String remainder) {
        if (remainder.startsWith("\"")) {
            return remainder.substring(1, remainder.indexOf('"', 1));
        }
        int dot = remainder.indexOf('.');
        return dot < 0 ? remainder : remainder.substring(0, dot);
    }
}
