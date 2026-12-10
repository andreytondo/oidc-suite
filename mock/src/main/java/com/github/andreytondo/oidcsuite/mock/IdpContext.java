package com.github.andreytondo.oidcsuite.mock;

import java.util.function.Supplier;

/** Shared state of one running mock; {@code issuer} is a supplier because the port is known only after binding. */
record IdpContext(MockIdpConfig config, TokenIssuer tokens, GrantStore grants, Supplier<String> issuer) {
}
