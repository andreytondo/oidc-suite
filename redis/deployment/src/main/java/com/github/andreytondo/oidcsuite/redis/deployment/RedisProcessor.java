package com.github.andreytondo.oidcsuite.redis.deployment;

import com.github.andreytondo.oidcsuite.redis.RedisStore;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class RedisProcessor {

    private static final String FEATURE = "oidc-suite-redis";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem store() {
        return AdditionalBeanBuildItem.unremovableOf(RedisStore.class);
    }
}
