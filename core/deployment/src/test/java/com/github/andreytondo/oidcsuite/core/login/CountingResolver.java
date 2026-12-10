package com.github.andreytondo.oidcsuite.core.login;

import java.util.concurrent.atomic.AtomicInteger;

import jakarta.enterprise.context.ApplicationScoped;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.OidcSuiteUserResolver;

@ApplicationScoped
public class CountingResolver implements OidcSuiteUserResolver {

    private final AtomicInteger calls = new AtomicInteger();

    @Override
    public OidcSuiteUser resolve(OidcSuiteUser user) {
        calls.incrementAndGet();
        return user;
    }

    int calls() {
        return calls.get();
    }
}
