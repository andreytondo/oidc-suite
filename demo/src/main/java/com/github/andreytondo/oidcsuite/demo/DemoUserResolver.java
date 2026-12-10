package com.github.andreytondo.oidcsuite.demo;

import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUserResolver;

/** Where an application would look the person up in its own database; here everyone becomes a member. */
@ApplicationScoped
public class DemoUserResolver implements OidcSuiteUserResolver {

    @Override
    public OidcSuiteUser resolve(OidcSuiteUser user) {
        return user.withRoles(Set.of("member"));
    }
}
