package com.github.andreytondo.oidcsuite.core.deployment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.eclipse.microprofile.config.ConfigProvider;

import com.github.andreytondo.oidcsuite.mock.MockIdpConfig;

import io.quarkus.deployment.IsLocalDevelopment;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.devui.spi.page.CardPageBuildItem;
import io.quarkus.devui.spi.page.Page;

/** The Dev UI card that lists the providers, how to sign in with each, and the fake users. */
class DevUiProcessor {

    private static final String DEFAULT_ROOT_PATH = "/auth";

    @BuildStep(onlyIf = IsLocalDevelopment.class)
    CardPageBuildItem card(List<DevProviderBuildItem> dedicated) {
        String rootPath = ConfigProvider.getConfig()
                .getOptionalValue("quarkus.oidc-suite.root-path", String.class).orElse(DEFAULT_ROOT_PATH);
        List<Map<String, Object>> providers = new ArrayList<>();
        for (ConfiguredProviders.Provider provider : ConfiguredProviders.read(dedicated).values()) {
            providers.add(Map.of(
                    "id", provider.id(),
                    "loginUrl", rootPath + "/" + provider.id() + "/login",
                    "mocked", provider.needsDevService(),
                    "users", provider.needsDevService() ? usersOf(provider) : List.of()));
        }
        CardPageBuildItem card = new CardPageBuildItem();
        card.addBuildTimeData("providers", providers);
        card.addPage(Page.webComponentPageBuilder()
                .title("Providers")
                .icon("font-awesome-solid:key")
                .componentLink("qwc-oidc-suite-providers.js"));
        return card;
    }

    private static List<Map<String, String>> usersOf(ConfiguredProviders.Provider provider) {
        return MockIdpConfig.defaults(provider.profile()).users().stream()
                .map(user -> Map.of("name", user.name(), "email", user.email()))
                .toList();
    }
}
