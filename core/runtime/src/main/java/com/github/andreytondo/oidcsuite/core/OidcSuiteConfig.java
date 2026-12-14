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
     * Keys, in Base64 (32 bytes each, for example {@code openssl rand -base64 32}), that encrypt the cached users
     * with AES-256-GCM before they reach the store. The user holds personal data, such as the CPF at gov.br, and
     * a shared store such as Redis keeps it outside this process. The first key encrypts; every key can decrypt,
     * so a key is replaced by adding the new one in front and dropping the old one once its entries have
     * expired (see {@code user-cache-ttl}). Without keys the users are stored in clear text. An entry that
     * cannot be decrypted is a cache miss, never an error.
     */
    Optional<List<String>> userCacheEncryptionKeys();

    /**
     * Where the suite keeps its shared state: cached users, request counters and revoked tokens.
     */
    Store store();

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
    interface Store {

        /**
         * How many entries the default, in-memory store holds. When it is full, expired entries go first and
         * then the one used least recently. To share the state between instances, declare a bean that
         * implements {@code OidcSuiteStore}; this setting then has no effect.
         */
        @WithDefault("50000")
        int maxEntries();

        /**
         * Whether the application refuses to start when the state is kept in this instance's memory, that is,
         * when no bean implements {@code OidcSuiteStore}. In memory, revocations are lost on restart and not
         * seen by other instances, and the rate limit counts per instance. Turn it on in production with more
         * than one instance, or wherever a revoked token must stay revoked.
         */
        @WithDefault("false")
        boolean requireShared();
    }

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

        /**
         * {@code GET <root-path>/.well-known/jwks.json}: the public keys that verify the application's own
         * tokens, so that other services can validate them. Served only when {@code credential.mode} is
         * {@code app-jwt}.
         */
        Endpoint jwks();

        /**
         * {@code POST <root-path>/logout}: revokes the application token sent as {@code Bearer}, or with
         * {@code ?all=true} every token issued to its user so far. Served only when {@code credential.mode} is
         * {@code app-jwt}.
         */
        Endpoint logout();

        /**
         * {@code POST <root-path>/<provider>/backchannel-logout}: where a provider announces that a user logged
         * out, so that the application tokens of that user are revoked at once. Register this URL as the
         * back-channel logout URI of the client at the provider. Served only when {@code credential.mode} is
         * {@code app-jwt}.
         */
        BackchannelLogoutEndpoint backchannelLogout();
    }

    @ConfigGroup
    interface BackchannelLogoutEndpoint {

        /**
         * Whether the endpoint is served.
         */
        @WithDefault("true")
        boolean enabled();

        /**
         * Limits how often one address may call the endpoint. The caller is the provider, not a user, so the
         * default is more generous than the token endpoint's. A request beyond it is turned away before its
         * token is read.
         */
        LogoutRateLimit rateLimit();
    }

    @ConfigGroup
    interface LogoutRateLimit {

        /**
         * Whether requests beyond the limit are answered with {@code 429}.
         */
        @WithDefault("true")
        boolean enabled();

        /**
         * How many requests one address may make in each window.
         */
        @WithDefault("120")
        int requests();

        /**
         * The length of the window.
         */
        @WithDefault("PT1M")
        Duration window();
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
         * address, in the store: per instance with the default one, shared with a store of your own. Behind a
         * proxy, enable {@code quarkus.http.proxy.proxy-address-forwarding} so that the address is the client's.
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

        /**
         * Locations of the RSA public keys (PEM) of previous signing keys. Their tokens are still accepted
         * and their keys are still published, until you remove them. To rotate, point
         * {@code sign-key-location} at the new key and list the public half of the old one here for as long
         * as {@code lifespan}.
         */
        Optional<List<String>> verificationKeyLocations();
    }
}
