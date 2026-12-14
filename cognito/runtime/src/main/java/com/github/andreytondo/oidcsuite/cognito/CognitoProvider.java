package com.github.andreytondo.oidcsuite.cognito;

import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.jwt.JsonWebToken;

import com.github.andreytondo.oidcsuite.core.Claims;
import com.github.andreytondo.oidcsuite.core.OidcSuiteConfig;
import com.github.andreytondo.oidcsuite.core.OidcSuiteProvider;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.ProviderConfig;

import io.quarkus.security.identity.SecurityIdentity;

/**
 * Sign in with an Amazon Cognito user pool. The groups of the user, in {@code cognito:groups}, become roles, and
 * the custom attributes of the pool ({@code custom:*}) become attributes of the user.
 */
@ApplicationScoped
public class CognitoProvider implements OidcSuiteProvider {

    public static final String ID = "cognito";

    private static final String GROUPS = "cognito:groups";
    private static final String CUSTOM_PREFIX = "custom:";

    private final CognitoConfig config;
    private final ProviderConfig common;

    @Inject
    CognitoProvider(CognitoConfig config, OidcSuiteConfig suite) {
        this.config = config;
        this.common = suite.providers().getOrDefault(ID, ProviderConfig.unconfigured());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ProviderConfig config() {
        return common;
    }

    @Override
    public Optional<String> defaultAuthServerUrl() {
        if (config.region().isEmpty() || config.userPoolId().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of("https://cognito-idp." + config.region().get() + ".amazonaws.com/" + config.userPoolId().get());
    }

    @Override
    public OidcSuiteUser toUser(SecurityIdentity identity) {
        OidcSuiteUser user = OidcSuiteUser.fromIdentity(ID, identity);
        if (!(identity.getPrincipal() instanceof JsonWebToken token)) {
            return user;
        }
        Optional<String> username = Claims.string(token, "cognito:username");
        if (username.isPresent()) {
            user = user.withAttribute("cognito:username", username.get());
        }
        Optional<String> phone = Claims.string(token, "phone_number");
        if (phone.isPresent()) {
            user = user.withAttribute("phone_number", phone.get());
        }
        for (String name : token.getClaimNames()) {
            if (name.startsWith(CUSTOM_PREFIX)) {
                user = user.withAttribute(name, Claims.string(token, name).orElse(""));
            }
        }
        return user.withRoles(Claims.strings(token, GROUPS));
    }

    @Override
    public List<String> defaultScopes() {
        return List.of("openid", "profile", "email");
    }
}
