package com.github.andreytondo.oidcsuite.core.event;

/** A login was refused, for instance by an {@code OidcSuiteUserResolver}. */
public record LoginFailed(String provider, String reason) {
}
