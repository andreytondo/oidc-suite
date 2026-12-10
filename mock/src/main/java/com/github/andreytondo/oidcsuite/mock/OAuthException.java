package com.github.andreytondo.oidcsuite.mock;

/** An RFC 6749 error, carrying the HTTP status and error code the endpoint must answer with. */
final class OAuthException extends RuntimeException {

    private final int status;
    private final String error;

    private OAuthException(int status, String error, String description) {
        super(description);
        this.status = status;
        this.error = error;
    }

    static OAuthException invalidRequest(String description) {
        return new OAuthException(400, "invalid_request", description);
    }

    static OAuthException invalidGrant(String description) {
        return new OAuthException(400, "invalid_grant", description);
    }

    static OAuthException invalidClient(String description) {
        return new OAuthException(401, "invalid_client", description);
    }

    static OAuthException unauthorizedClient(String description) {
        return new OAuthException(400, "unauthorized_client", description);
    }

    static OAuthException unsupportedGrantType(String description) {
        return new OAuthException(400, "unsupported_grant_type", description);
    }

    int status() {
        return status;
    }

    String error() {
        return error;
    }
}
