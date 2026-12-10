package com.github.andreytondo.oidcsuite.core.runtime;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

/** Publishes suite events to both synchronous and asynchronous CDI observers. */
@ApplicationScoped
public class OidcSuiteEvents {

    private final Event<Object> events;

    @Inject
    OidcSuiteEvents(Event<Object> events) {
        this.events = events;
    }

    public void publish(Object event) {
        events.fire(event);
        events.fireAsync(event);
    }
}
