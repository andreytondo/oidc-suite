package com.github.andreytondo.oidcsuite.core.login;

import java.util.Set;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUserResolver;

@ApplicationScoped
@Priority(300)
public class HighPriorityResolver implements OidcSuiteUserResolver {

    @Override
    public OidcSuiteUser resolve(OidcSuiteUser user) {
        return user.withRoles(Set.of("member")).withAttribute("trail", "high");
    }
}
