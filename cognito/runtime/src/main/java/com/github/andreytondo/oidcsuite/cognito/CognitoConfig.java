package com.github.andreytondo.oidcsuite.cognito;

import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;

/**
 * Options specific to Amazon Cognito. The settings every provider has, such as {@code client-id}, go under
 * {@code quarkus.oidc-suite.providers.cognito}.
 */
@ConfigMapping(prefix = "quarkus.oidc-suite.cognito")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface CognitoConfig {

    /**
     * The AWS region of the user pool, such as {@code sa-east-1}. Together with {@code user-pool-id} it gives
     * the {@code auth-server-url}, unless that one is set.
     */
    Optional<String> region();

    /**
     * The id of the user pool, such as {@code sa-east-1_AbCdEfGhI}.
     */
    Optional<String> userPoolId();
}
