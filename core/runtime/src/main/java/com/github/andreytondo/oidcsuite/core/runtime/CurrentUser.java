package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;

import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;

/** Gives the application access to the user of the current request. */
@ApplicationScoped
public class CurrentUser {

    private final SecurityIdentity identity;

    @Inject
    CurrentUser(SecurityIdentity identity) {
        this.identity = identity;
    }

    public Optional<OidcSuiteUser> get() {
        return OidcSuiteUser.from(identity);
    }

    public OidcSuiteUser require() {
        return get().orElseThrow(UnauthorizedException::new);
    }
}
