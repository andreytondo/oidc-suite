package com.github.andreytondo.oidcsuite.core.login;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import com.github.andreytondo.oidcsuite.core.event.LoginFailed;
import com.github.andreytondo.oidcsuite.core.event.LoginSucceeded;

@ApplicationScoped
public class EventRecorder {

    private final List<Object> events = new CopyOnWriteArrayList<>();

    void onLoginSucceeded(@Observes LoginSucceeded event) {
        events.add(event);
    }

    void onLoginFailed(@Observes LoginFailed event) {
        events.add(event);
    }

    List<Object> events() {
        return List.copyOf(events);
    }
}
