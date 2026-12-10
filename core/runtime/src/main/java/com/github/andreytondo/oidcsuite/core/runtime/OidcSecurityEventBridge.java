package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.event.LoggedOut;
import com.github.andreytondo.oidcsuite.core.event.LoginSucceeded;
import com.github.andreytondo.oidcsuite.core.event.TokensRefreshed;

import io.quarkus.oidc.SecurityEvent;
import io.quarkus.oidc.runtime.OidcUtils;
import io.quarkus.security.identity.SecurityIdentity;

/** Translates the session events of {@code quarkus-oidc} into the events of the suite. */
@ApplicationScoped
public class OidcSecurityEventBridge {

    private final OidcSuiteEvents events;

    @Inject
    OidcSecurityEventBridge(OidcSuiteEvents events) {
        this.events = events;
    }

    void onSecurityEvent(@Observes SecurityEvent event) {
        SecurityIdentity identity = event.getSecurityIdentity();
        if (identity == null) {
            return;
        }
        switch (event.getEventType()) {
            case OIDC_LOGIN -> OidcSuiteUser.from(identity).ifPresent(user -> events.publish(new LoginSucceeded(user)));
            case OIDC_SESSION_REFRESHED, OIDC_SESSION_EXPIRED_AND_REFRESHED ->
                providerOf(identity).ifPresent(provider -> events.publish(new TokensRefreshed(provider)));
            case OIDC_LOGOUT_RP_INITIATED, OIDC_LOGOUT_RP_INITIATED_SESSION_EXPIRED, OIDC_BACKCHANNEL_LOGOUT_COMPLETED,
                    OIDC_FRONTCHANNEL_LOGOUT_COMPLETED ->
                providerOf(identity).ifPresent(provider -> events.publish(new LoggedOut(provider)));
            default -> {
            }
        }
    }

    private static Optional<String> providerOf(SecurityIdentity identity) {
        return Optional.ofNullable(identity.getAttribute(OidcUtils.TENANT_ID_ATTRIBUTE));
    }
}
