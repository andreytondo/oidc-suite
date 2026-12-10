package com.github.andreytondo.oidcsuite.core;

/**
 * Hook to adapt the signed-in user to the application: provision a local account, map roles or refuse
 * the login by throwing {@link LoginDeniedException}.
 * <p>
 * Implement it as a CDI bean. Resolvers run on a worker thread, once per authenticated request, in
 * descending {@code @Priority} order, so keep them cheap or cache what they load.
 */
@FunctionalInterface
public interface OidcSuiteUserResolver {

    OidcSuiteUser resolve(OidcSuiteUser user);
}
