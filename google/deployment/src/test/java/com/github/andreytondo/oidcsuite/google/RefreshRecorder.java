package com.github.andreytondo.oidcsuite.google;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import com.github.andreytondo.oidcsuite.core.event.TokensRefreshed;

@ApplicationScoped
public class RefreshRecorder {

    private final List<String> providers = new CopyOnWriteArrayList<>();

    void onTokensRefreshed(@Observes TokensRefreshed event) {
        providers.add(event.provider());
    }

    List<String> providers() {
        return List.copyOf(providers);
    }
}
