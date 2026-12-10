package com.github.andreytondo.oidcsuite.mock;

/** What a refresh token lets its holder obtain again. */
record RefreshGrant(MockUser user, String scope) {
}
