package com.github.andreytondo.oidcsuite.core.event;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;

/** A user completed the login. */
public record LoginSucceeded(OidcSuiteUser user) {
}
