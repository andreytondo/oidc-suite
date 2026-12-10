package com.github.andreytondo.oidcsuite.core.login;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;

import com.github.andreytondo.oidcsuite.core.LoginDeniedException;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUserResolver;

@ApplicationScoped
@Priority(100)
public class LowPriorityResolver implements OidcSuiteUserResolver {

    static final String DENIAL_REASON = "account is not allowed";

    @Override
    public OidcSuiteUser resolve(OidcSuiteUser user) {
        if (user.subject().equals(TestIdp.JOAO.subject())) {
            throw new LoginDeniedException(DENIAL_REASON);
        }
        return user.withAttribute("trail", user.attributes().get("trail") + ",low");
    }
}
