package com.github.andreytondo.oidcsuite.core.deployment;

import com.github.andreytondo.oidcsuite.core.OidcSuiteObserver;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUserResolver;
import com.github.andreytondo.oidcsuite.core.runtime.AppJwt;
import com.github.andreytondo.oidcsuite.core.runtime.BackChannelLogout;
import com.github.andreytondo.oidcsuite.core.runtime.CodeExchange;
import com.github.andreytondo.oidcsuite.core.runtime.CurrentUser;
import com.github.andreytondo.oidcsuite.core.runtime.InMemoryStore;
import com.github.andreytondo.oidcsuite.core.runtime.Observers;
import com.github.andreytondo.oidcsuite.core.runtime.OidcSecurityEventBridge;
import com.github.andreytondo.oidcsuite.core.runtime.OidcSuiteEvents;
import com.github.andreytondo.oidcsuite.core.runtime.OidcSuiteIdentityAugmentor;
import com.github.andreytondo.oidcsuite.core.runtime.OidcSuiteRoutes;
import com.github.andreytondo.oidcsuite.core.runtime.OidcSuiteTenantConfigResolver;
import com.github.andreytondo.oidcsuite.core.runtime.ProviderProbe;
import com.github.andreytondo.oidcsuite.core.runtime.ProviderRegistry;
import com.github.andreytondo.oidcsuite.core.runtime.ProviderSelector;
import com.github.andreytondo.oidcsuite.core.runtime.TenantConfigs;
import com.github.andreytondo.oidcsuite.core.runtime.TokenRevocations;
import com.github.andreytondo.oidcsuite.core.runtime.UserCache;
import com.github.andreytondo.oidcsuite.core.store.OidcSuiteStore;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.arc.deployment.UnremovableBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class CoreProcessor {

    private static final String FEATURE = "oidc-suite";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem beans() {
        return AdditionalBeanBuildItem.builder()
                .setUnremovable()
                .addBeanClasses(ProviderRegistry.class, TenantConfigs.class, ProviderSelector.class,
                        OidcSuiteTenantConfigResolver.class, OidcSuiteIdentityAugmentor.class,
                        OidcSecurityEventBridge.class, OidcSuiteEvents.class, CurrentUser.class,
                        UserCache.class, Observers.class, ProviderProbe.class, InMemoryStore.class, TokenRevocations.class,
                        BackChannelLogout.class,
                        AppJwt.class,
                        CodeExchange.class,
                        OidcSuiteRoutes.class)
                .build();
    }

    @BuildStep
    UnremovableBeanBuildItem keepExtensionPoints() {
        return UnremovableBeanBuildItem.beanTypes(OidcSuiteProvider.class, OidcSuiteUserResolver.class,
                OidcSuiteStore.class, OidcSuiteObserver.class);
    }
}
