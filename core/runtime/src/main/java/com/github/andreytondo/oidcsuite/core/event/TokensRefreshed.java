package com.github.andreytondo.oidcsuite.core.event;

/** The tokens of a session were renewed with the provider. */
public record TokensRefreshed(String provider) {
}
