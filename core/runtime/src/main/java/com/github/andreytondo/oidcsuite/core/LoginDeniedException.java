package com.github.andreytondo.oidcsuite.core;

/** Thrown by an {@link OidcSuiteUserResolver} to refuse the login of a user. */
public class LoginDeniedException extends RuntimeException {

    public LoginDeniedException(String reason) {
        super(reason);
    }
}
