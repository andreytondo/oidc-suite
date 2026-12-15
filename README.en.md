# Quarkus OIDC Suite

Login with OpenID Connect providers for Quarkus applications, built on top of `quarkus-oidc`. A core takes care of what repeats in every project (login routes, a unified user, events, extension points), and each provider is an extension you add if you need it.

*Português: veja o [README.md](README.md).*

| Module | What it is for |
|---|---|
| `quarkus-oidc-suite-core` | The core. Already serves any OpenID Connect provider with configuration alone. |
| `quarkus-oidc-suite-google` | Google: domain restriction, Google Identity Services and offline access. |
| `quarkus-oidc-suite-govbr` | gov.br (Brazil's federal login): CPF, account level and seals, photo and companies. |
| `quarkus-oidc-suite-keycloak` | Keycloak: URL from server and realm, realm and client roles. |
| `quarkus-oidc-suite-entra` | Microsoft Entra ID: multi-tenant, tenant list, app roles and groups, group overage via Graph, guests and personal accounts. |
| `quarkus-oidc-suite-okta` | Okta: URL from domain and authorization server, groups as roles. |
| `quarkus-oidc-suite-auth0` | Auth0: API audience and roles in a namespaced claim. |
| `quarkus-oidc-suite-cognito` | Amazon Cognito: URL from region and pool, groups and `custom:*` attributes. |
| `quarkus-oidc-suite-redis` | Shared state (cache, rate limit, revocations) in Redis. |
| `quarkus-oidc-suite-observability` | Micrometer metrics (`oidc.suite.*`) and provider health. |
| `quarkus-oidc-suite-mock` | A fake OpenID Connect provider for development and tests. |

## Getting started

```xml
<dependency>
    <groupId>com.github.andreytondo.oidcsuite</groupId>
    <artifactId>quarkus-oidc-suite-govbr</artifactId>
    <version>${oidc-suite.version}</version>
</dependency>
```

```properties
quarkus.oidc-suite.providers.govbr.client-id=${GOVBR_CLIENT_ID}
quarkus.oidc-suite.providers.govbr.client-secret=${GOVBR_CLIENT_SECRET}
```

`GET /auth/govbr/login` starts the login and `GET /auth/me` returns the user. In `dev` and `test` mode, without credentials, a fake gov.br takes its place, with fictional users.

## What comes built in

- Four flows: server-side login, SPA with the server as BFF, SPA that sends a Bearer token, and SPA that hands a `code` or ID token to the backend.
- Credential handed to the SPA: the provider's ID token or a JWT of the application's own (`app-jwt`).
- Several providers at once, with open-redirect protection.
- Extension points: user resolvers, CDI events, your own providers, a store (`OidcSuiteStore`) and metrics (`OidcSuiteObserver`).
- Revocation, key rotation (JWKS) and provider-initiated logout for `app-jwt`.
- Dev Services (fake provider) and a Dev UI card.

## Installation

The artifacts are published to GitHub Packages. GitHub requires authentication even for public packages: create a personal access token with the `read:packages` scope and declare it in `~/.m2/settings.xml`:

```xml
<settings>
  <servers>
    <server>
      <id>github</id>
      <username>YOUR_USER</username>
      <password>YOUR_TOKEN</password>
    </server>
  </servers>
</settings>
```

In the application's `pom.xml`, add the repository and the BOM, and then the extensions you use:

```xml
<repositories>
  <repository>
    <id>github</id>
    <url>https://maven.pkg.github.com/andreytondo/oidc-suite</url>
  </repository>
</repositories>

<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.github.andreytondo.oidcsuite</groupId>
      <artifactId>quarkus-oidc-suite-bom</artifactId>
      <version>1.0.0</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>com.github.andreytondo.oidcsuite</groupId>
    <artifactId>quarkus-oidc-suite-google</artifactId>
  </dependency>
</dependencies>
```

Versions follow [semantic versioning](https://semver.org/).

## Demo

```bash
mvn -Pdemo install -DskipTests
mvn -Pdemo -pl demo quarkus:dev
```

Open `http://localhost:8080`.

## Documentation

The documentation, in Portuguese and English, lives in `core/docs`, `google/docs`, `govbr/docs`, `keycloak/docs`, `entra/docs`, `okta/docs`, `auth0/docs` and `cognito/docs` (Antora). To build the site locally:

```bash
npm install
npm run docs
npx http-server target/site
```

On every change to `main`, the `docs` workflow publishes the site to GitHub Pages.

## Development

Requires Java 21 and Maven. `mvn install` compiles, tests and generates the configuration reference.

## Security and changes

To report a vulnerability, see [SECURITY.md](SECURITY.md). What the suite defends against, and with what proof, is in [THREAT_MODEL.en.md](THREAT_MODEL.en.md). The release history is in [CHANGELOG.md](CHANGELOG.md) (in Portuguese).

## License

Apache License 2.0.
