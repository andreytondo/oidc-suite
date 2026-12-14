package com.github.andreytondo.oidcsuite.core.runtime;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import com.github.andreytondo.oidcsuite.core.OidcSuiteObserver;

import io.quarkus.arc.All;

/** Tells every {@link OidcSuiteObserver} what happened, and keeps a failing one from breaking a request. */
@ApplicationScoped
public class Observers {

    static final Observers NONE = new Observers(List.of());

    private static final Logger LOG = Logger.getLogger(Observers.class);

    private final List<OidcSuiteObserver> observers;

    @Inject
    Observers(@All List<OidcSuiteObserver> observers) {
        this.observers = observers;
    }

    void userCacheLookup(boolean hit) {
        each(observer -> observer.userCacheLookup(hit));
    }

    void rateLimited() {
        each(OidcSuiteObserver::rateLimited);
    }

    void providerCall(String provider, String operation, Duration duration, boolean success) {
        each(observer -> observer.providerCall(provider, operation, duration, success));
    }

    void tokenRequest(String provider, String outcome) {
        each(observer -> observer.tokenRequest(provider, outcome));
    }

    private void each(Consumer<OidcSuiteObserver> call) {
        for (OidcSuiteObserver observer : observers) {
            try {
                call.accept(observer);
            } catch (RuntimeException e) {
                LOG.warn("An OidcSuiteObserver failed", e);
            }
        }
    }
}
