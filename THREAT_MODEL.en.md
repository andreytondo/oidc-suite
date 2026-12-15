# Threat model

*Português: veja o [THREAT_MODEL.md](THREAT_MODEL.md).*

This document lists what the suite defends against, from whom and with what proof. Each threat points to the test that covers it. Where there is no test, it says so: **no automated test**. It does not replace an independent audit. It was written by the people who maintain the code, with the same blind spots as whoever wrote it.

See also the [Security](core/docs/modules/en/pages/security.adoc) page, which describes what the suite guarantees and what is left to the application, and the [security policy](SECURITY.md).

## Assets

| Asset | Why it matters |
| --- | --- |
| The provider's `client-secret` | Whoever has it impersonates the application to the provider |
| The `app-jwt` private key | Whoever has it issues tokens for any user |
| The user's tokens (`access_token`, `refresh_token`, `app-jwt`, session cookie) | Whoever has them acts as the user |
| `OidcSuiteUser` (e-mail, CPF at gov.br, groups) | Personal data (LGPD/GDPR) and the basis of authorization decisions |
| Shared state (revocations, counters, cache) | Decides whether a revoked token becomes valid again |

## Trust boundaries

```
browser / SPA ──(1)──► suite (/auth/* routes, protected resources) ──(2)──► identity provider
                                   │
                                   ├──(3)──► store (memory, Redis, ...)
                                   └──(4)──► Microsoft Graph (Entra only)
```

1. Everything that comes from the client is hostile: body, headers, tokens, redirect parameters.
2. The provider is trusted to say who the user is, not to say who we are. A token's `iss` only chooses which provider verifies it.
3. The store is trusted for availability, and only in part for integrity (see T20).
4. Graph is called with the user's own access token.

Out of scope: `quarkus-oidc`, Quarkus, the JVM, the provider and the operating system. Flaws in them are reported to their respective projects.

## Threats and defenses

### Tokens

| # | Threat | Defense | Proof |
| --- | --- | --- | --- |
| T1 | Unsigned token (`alg=none`, in any capitalization, or without the third segment) | The tenant accepts only the provider's or the `app-jwt` keys | `TokenAttacksTest` (`aTokenThatNeedsNoSignatureIsRefused`, `aTokenWithoutItsSignatureIsRefused`, `anIdTokenThatNeedsNoSignatureCannotBeExchanged`); `BackChannelLogoutTest.aLogoutTokenThatNeedsNoSignatureIsRefused` |
| T2 | Algorithm confusion: `HS256/384/512` with the public key (or the `client-secret`) as the secret | The algorithm is fixed by the tenant, not by the token header | `TokenAttacksTest.aSymmetricAlgorithmKeyedWithThePublicKeyIsRefused`, `anIdTokenKeyedWithTheClientSecretIsRefused`; `BackChannelLogoutTest.aLogoutTokenKeyedWithTheClientSecretIsRefused` |
| T3 | Claims edited after signing (`sub`, `groups`) | Signature verification | `TokenAttacksTest.editedClaimsDoNotKeepTheOriginalSignature`; `BackChannelLogoutTest.aTokenSignedByAnotherPartyIsRefused` |
| T4 | Unknown, missing, huge or path-like `kid` | Only the listed keys are accepted; the `kid` is the key's fingerprint | `TokenAttacksTest.aKeyIdThatIsNotOursIsRefused`; `AppJwtRotationTest.tokensOfAnUnlistedKeyAreRejected`, `aTokenCannotClaimAnotherKeyIdToBeVerifiedWithIt` |
| T5 | Token signed with a key of its own, but carrying a provider's `iss` | `iss` only chooses the tenant; the signature is verified with that provider's keys | `TenantRoutingAbuseTest` |
| T6 | Token from another client of the same provider (confused deputy) | `aud` must contain the `client-id` (or `audience`) | `AudienceTest`, `BearerAudienceTest`; `BackChannelLogoutTest.aLogoutTokenForAnotherClientIsRefused` |
| T7 | Expired token | `exp` validation | `ExpiredIdTokenTest` |
| T8 | Replay of an `id_token` from another login | `nonce` checked when sent, mandatory with `require-nonce` | `NonceTest` |
| T9 | A revoked token keeps working | Revocation by `jti` and by user, checked on every request; **fail-closed** if the store fails | `AppJwtRevocationTest`; `BackChannelLogoutTest` (revokes only the right user) |
| T10 | Compromised signing key | Rotation without dropping sessions (`verification-key-locations`); the JWKS publishes only the public key | `AppJwtRotationTest`, `AppJwtJwksTest`. The suite **does not detect** the compromise; the replacement procedure is in the documentation |

### Provider-initiated logout

| # | Threat | Defense | Proof |
| --- | --- | --- | --- |
| T11 | Someone forges a `logout_token` to sign a user out (targeted denial of service) | Signature, issuer, audience, event and `sub` required; no `nonce`; an `id_token` does not qualify | `BackChannelLogoutTest` (forged, another issuer, another client, with `nonce`, `id_token`) |
| T12 | Replay of the same `logout_token` | Single-use `jti` in the store | `BackChannelLogoutTest.aLogoutTokenWorksOnlyOnce`. With the in-memory store and several instances, the rule holds per instance (T19) |
| T13 | Flooding the endpoint (it is public) or forcing JWKS fetches | Per-address limit before reading the token; maximum body of 16 KiB; the key fetch triggered by an invalid signature happens at most every 10 s | `BackChannelRateLimitTest`, `BackChannelLogoutTest.anOversizedBodyIsRefused`. The 10 s interval has **no automated test** |

### Login flows and redirects

| # | Threat | Defense | Proof |
| --- | --- | --- | --- |
| T14 | Open redirect after login | `redirect` accepts only own paths or listed origins | `EndpointsTest.loginIgnoresRedirectsToOtherSites`, `RedirectPolicyTest` |
| T15 | Authorization code intercepted or reused | PKCE on by default; the `code` is single-use and never resent on retry | `EndpointsTest.usedCodeIsRejected`, `wrongVerifierIsRejected` |
| T16 | Session cookie stolen by script or sent over HTTP | Always `HttpOnly`, `Secure` over HTTPS or `force-secure`, `SameSite=Lax` | `TenantConfigFactoryTest` (the configuration). There is **no end-to-end test** of the cookie attributes |
| T17 | A slow or down provider ties up threads | Bounded timeout and number of attempts; failure becomes `502` | `CodeExchangeTest` |

### Availability and shared state

| # | Threat | Defense | Proof |
| --- | --- | --- | --- |
| T18 | Brute force or flooding of `/token` and `/refresh` | Per-address limit in a sliding window, 16 KiB body | `TokenRateLimitTest`, `RateLimiterTest`, `TokenAttacksTest.anOversizedBodyIsRefusedBeforeItIsRead`. **Residual risk:** the address comes from the proxy (`proxy-address-forwarding`); misconfigured, all clients look like one, or a client forges its address |
| T19 | Lost revocation: in-memory store with several instances, or after a restart | Startup warning; with `store.require-shared=true` the application does not even start without a shared store; Redis or a store of your own solves it | `RequireSharedStoreTest`, `RedisSharedStateTest`. The warning (without the option on) has **no automated test** |
| T20 | Whoever can write to Redis deletes revocations, resets counters or injects a user into the cache | With `user-cache-encryption-keys`, an injected user does not decrypt (the entry's key goes in as associated data) | `ValueCipherTest`, `RedisEncryptedCacheTest`. **Not protected:** deleting revocations and counters. Treat whoever can write to the store as whoever controls the application |
| T21 | Personal data readable in Redis | Encryption of the user cache | `RedisEncryptedCacheTest`. Data remains readable in the application's memory and in any logs it writes itself |
| T22 | A store outage takes login down | Limiter and cache fail open; revocation fails closed | `RateLimiterTest.letsRequestsThroughWhenTheStoreFails`; `CustomStoreTest` |

### Others

| # | Threat | Defense | Proof |
| --- | --- | --- | --- |
| T23 | Fake provider exposed in production | It exists only as Dev Services and only starts in dev and test | **No automated test** that it does not start in production (Quarkus Dev Services act only in dev and test). Not including the `mock` module in the production image is **the deployer's responsibility** |
| T24 | Missing groups from Entra overage turn into improper access | Without Graph, login proceeds with `groups_overage=true` and **without** the groups, never with presumed groups | Entra module tests (`GroupOverageTest`, `GroupOverageUnavailableTest`) |
| T25 | A guest or personal account treated as one from the organization | `account_type` and `tid` checked; `#EXT#` does not become an e-mail | Entra module tests (`AccountTypesTest`, `TenantKindTest`) |
| T26 | Leaking internal details in errors | Generic `application/problem+json` responses | Partial coverage in the endpoint tests. **No test sweeps all error responses** |
| T27 | Personal data in metrics and health | Tags only with the provider id and a short outcome | `MetricsTest` checks the metrics; that **no** tag carries personal data is not tested, only guaranteed by the code |
| T28 | Vulnerable or tampered dependencies | Daily Dependabot (Maven and Actions); CodeQL (through GitHub's default setup on the repository), a CVE scan of the dependencies (OWASP `dependency-check`, fails from CVSS 7) and a CycloneDX SBOM per build, attached to each release (`.github/workflows/security.yml`) | The workflows. The SBOM and the `dependency-check` ran in CI on 2026-12-14: no runtime artifact had a CVE with CVSS 7 or higher. The scan covers only the runtime artifacts; Testcontainers and the Keycloak admin client (test and build time only) had CVEs and were left out on purpose. The scan runs on `main`, weekly, on demand and on PRs that change a `pom.xml` |

## What this model does not cover

- An attacker with code execution in the application or access to the `client-secret` and the keys.
- Logic flaws in the application that uses the suite (authorization, `OidcSuiteUserResolver`).
- Timing attacks and side channels. Nothing was measured.
- Fuzzing. The tests cover the known attacks listed above, not random inputs.
- An external audit. For production use in sensitive services, an independent review of at least `AppJwt`, `BackChannelLogout` and `CodeExchange` is recommended.

## How to maintain it

Any change to `AppJwt`, `BackChannelLogout`, `CodeExchange`, `TokenHandler`, `RedirectPolicy`, `RateLimiter` or `TenantConfigs` must revisit the matching row and add the missing test. A new threat enters this table before it is fixed, with the "Proof" column filled in or marked as having no test.
