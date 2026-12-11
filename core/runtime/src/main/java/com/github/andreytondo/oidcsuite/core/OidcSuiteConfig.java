package com.github.andreytondo.oidcsuite.core;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigDocMapKey;
import io.quarkus.runtime.annotations.ConfigGroup;
import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/** Configuration shared by all providers of the suite. */
@ConfigMapping(prefix = "quarkus.oidc-suite")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface OidcSuiteConfig {

    /**
     * Path under which the suite serves its endpoints. The callback of each provider is
     * {@code <root-path>/<provider>/callback}.
     */
    @WithDefault("/auth")
    String rootPath();

    /**
     * Provider used for requests that cannot be tied to one by path, session or token issuer.
     */
    Optional<String> defaultProvider();

    /**
     * Where the browser goes after a login that did not ask for a specific destination.
     */
    @WithDefault("/")
    String postLoginRedirect();

    /**
     * Where the browser goes after logging out of a provider.
     */
    @WithDefault("/")
    String postLogoutRedirect();

    /**
     * Origins, besides the application itself, a login may redirect back to. Only relative paths are
     * accepted when empty.
     */
    Optional<List<String>> allowedRedirectOrigins();

    /**
     * How long the user built for a token (provider data and resolvers included) is reused instead of being
     * rebuilt on every request. Zero disables the cache.
     */
    @WithDefault("PT1M")
    Duration userCacheTtl();

    /**
     * How many users the cache holds. When it is full, the one used least recently is dropped.
     */
    @WithDefault("10000")
    int userCacheMaxEntries();

    /**
     * The session cookie of the providers' login. It is always {@code HttpOnly}.
     */
    SessionCookie sessionCookie();

    /**
     * How the suite talks to a provider when it trades an authorization code for tokens.
     */
    Exchange exchange();

    /**
     * What the application hands to a signed-in single-page application.
     */
    Credential credential();

    /**
     * The endpoints the suite serves under {@code root-path}.
     */
    Endpoints endpoints();

    /**
     * The identity providers, by id. Providers without a dedicated extension exist only here; the ones with
     * an extension, such as {@code govbr}, read their common settings from here too.
     */
    @ConfigDocMapKey("provider")
    Map<String, ProviderConfig> providers();

    @ConfigGroup
    interface SessionCookie {

        /**
         * Whether the cookie is marked {@code Secure} even when the request reached the application over
         * plain HTTP, which is what happens behind a proxy that terminates TLS and does not forward the
         * scheme. Without it the cookie is {@code Secure} only on HTTPS requests.
         */
        @WithDefault("false")
        boolean forceSecure();

        /**
         * The {@code SameSite} attribute. {@code lax} lets the cookie travel on the top-level navigation
         * that ends a login; {@code strict} breaks that return, and {@code none} requires {@code Secure}.
         */
        @WithDefault("lax")
        SameSite sameSite();

        enum SameSite {
            LAX,
            STRICT,
            NONE
        }
    }

    @ConfigGroup
    interface Exchange {

        /**
         * How long a call to the provider may take before it is given up.
         */
        @WithDefault("PT5S")
        Duration timeout();

        /**
         * How many times the discovery request is repeated after a network failure, a timeout or a server
         * error. The code itself is never resent, because a provider may have consumed it already.
         */
        @WithDefault("1")
        int retries();

        /**
         * How long the token endpoint found by discovery is remembered before it is looked up again.
         */
        @WithDefault("PT1H")
        Duration discoveryTtl();
    }

    @ConfigGroup
    interface Endpoints {

        /**
         * {@code GET <root-path>/providers}: the providers a login page can offer.
         */
        Endpoint providers();

        /**
         * {@code GET <root-path>/<provider>/login}: starts a login and sends the browser back afterwards.
         */
        Endpoint login();

        /**
         * {@code POST <root-path>/<provider>/token}: signs in a single-page application that obtained a code or
         * an ID token itself.
         */
        TokenEndpoint token();

        /**
         * {@code POST <root-path>/<provider>/refresh}: trades the {@code refresh_token} the provider issued for
         * new tokens. Providers that issue none, such as gov.br, answer {@code 401}. Shares the rate limit of the
         * token endpoint.
         */
        Endpoint refresh();

        /**
         * {@code GET <root-path>/me}: the signed-in user.
         */
        Endpoint me();
    }

    @ConfigGroup
    interface Endpoint {

        /**
         * Whether the endpoint is served.
         */
        @WithDefault("true")
        boolean enabled();
    }

    @ConfigGroup
    interface TokenEndpoint {

        /**
         * Whether the endpoint is served.
         */
        @WithDefault("true")
        boolean enabled();

        /**
         * Whether an ID token sent directly must carry the {@code nonce} the client sends along. Without it, a
         * nonce is checked only when the client sends one. A code exchange is not affected.
         */
        @WithDefault("false")
        boolean requireNonce();

        /**
         * Limits how often one client may call the endpoint.
         */
        RateLimit rateLimit();
    }

    @ConfigGroup
    interface RateLimit {

        /**
         * Whether requests beyond the limit are answered with {@code 429}. The count is kept per client
         * address and per instance; behind a proxy, enable {@code quarkus.http.proxy.proxy-address-forwarding}
         * so that the address is the client's.
         */
        @WithDefault("true")
        boolean enabled();

        /**
         * How many requests one client may make in each window.
         */
        @WithDefault("30")
        int requests();

        /**
         * The length of the window.
         */
        @WithDefault("PT1M")
        Duration window();
    }

    @ConfigGroup
    interface Credential {

        /**
         * {@code oidc-session} gives the provider's ID token back, so the application keeps trusting the
         * provider; {@code app-jwt} gives a token signed by the application itself.
         */
        @WithDefault("oidc-session")
        Mode mode();

        /**
         * Settings of the application's own token, used when {@code mode} is {@code app-jwt}.
         */
        AppJwt appJwt();

        enum Mode {
            OIDC_SESSION,
            APP_JWT
        }
    }

    @ConfigGroup
    interface AppJwt {

        /**
         * The {@code iss} claim of the tokens the application issues.
         */
        @WithDefault("oidc-suite")
        String issuer();

        /**
         * How long an issued token is valid.
         */
        @WithDefault("PT1H")
        Duration lifespan();

        /**
         * Location of the RSA private key (PEM, PKCS#8) that signs the tokens. Its public half is derived to
         * verify them. Without it a key is generated at startup, which invalidates every token on restart and
         * is not shared between instances.
         */
        Optional<String> signKeyLocation();
    }
}
