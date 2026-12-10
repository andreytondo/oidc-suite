package com.github.andreytondo.oidcsuite.core.event;

/** A user's session with the provider ended. */
public record LoggedOut(String provider) {
}
