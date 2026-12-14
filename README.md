# Quarkus OIDC Suite

Login com provedores OpenID Connect para aplicações Quarkus, construído sobre o `quarkus-oidc`. Um núcleo cuida do que se repete em todo projeto (rotas de login, usuário unificado, eventos, pontos de extensão) e cada provedor é uma extensão que você adiciona se precisar.

| Módulo | Para que serve |
|---|---|
| `quarkus-oidc-suite-core` | Núcleo. Já atende qualquer provedor OpenID Connect só com configuração. |
| `quarkus-oidc-suite-google` | Google: restrição de domínio, Google Identity Services e acesso offline. |
| `quarkus-oidc-suite-govbr` | gov.br: CPF, nível e selos da conta, foto e empresas. |
| `quarkus-oidc-suite-keycloak` | Keycloak: URL por servidor e _realm_, papéis de _realm_ e de cliente. |
| `quarkus-oidc-suite-entra` | Microsoft Entra ID: multi-_tenant_, lista de _tenants_, _app roles_ e grupos. |
| `quarkus-oidc-suite-okta` | Okta: URL por domínio e servidor de autorização, grupos como roles. |
| `quarkus-oidc-suite-auth0` | Auth0: audiência da API e papéis em _claim_ com _namespace_. |
| `quarkus-oidc-suite-cognito` | Amazon Cognito: URL por região e pool, grupos e atributos `custom:*`. |
| `quarkus-oidc-suite-redis` | Estado compartilhado (cache, limite de requisições, revogações) no Redis. |
| `quarkus-oidc-suite-observability` | Métricas Micrometer (`oidc.suite.*`) e saúde dos provedores. |
| `quarkus-oidc-suite-mock` | Provedor OpenID Connect falso para desenvolvimento e testes. |

## Começando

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

`GET /auth/govbr/login` inicia o login e `GET /auth/me` devolve o usuário. Em modo `dev` e `test`, sem credenciais, um gov.br falso entra no lugar, com usuários fictícios.

## O que vem pronto

- Quatro fluxos: login no servidor, SPA com o servidor como BFF, SPA que envia o Bearer e SPA que entrega `code` ou ID token ao backend.
- Credencial entregue à SPA: o ID token do provedor ou um JWT da própria aplicação (`app-jwt`).
- Vários provedores ao mesmo tempo, com proteção contra _open redirect_.
- Pontos de extensão: resolvers de usuário, eventos CDI, provedores próprios, armazenamento (`OidcSuiteStore`) e métricas (`OidcSuiteObserver`).
- Revogação, rotação de chave (JWKS) e logout iniciado pelo provedor para o `app-jwt`.
- Dev Services (provedor falso) e card no Dev UI.

## Instalação

Os artefatos são publicados no GitHub Packages. O GitHub exige autenticação mesmo para pacotes públicos: crie um _personal access token_ com o escopo `read:packages` e declare-o no `~/.m2/settings.xml`:

```xml
<settings>
  <servers>
    <server>
      <id>github</id>
      <username>SEU_USUARIO</username>
      <password>SEU_TOKEN</password>
    </server>
  </servers>
</settings>
```

No `pom.xml` da aplicação, adicione o repositório e o BOM, e depois as extensões que usar:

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

As versões seguem o [versionamento semântico](https://semver.org/lang/pt-BR/).

## Demonstração

```bash
mvn -Pdemo install -DskipTests
mvn -Pdemo -pl demo quarkus:dev
```

Abra `http://localhost:8080`.

## Documentação

A documentação, em português e em inglês, está em `core/docs`, `google/docs`, `govbr/docs`, `keycloak/docs`, `entra/docs`, `okta/docs`, `auth0/docs` e `cognito/docs` (Antora). Para gerar o site localmente:

```bash
npm install
npm run docs
npx http-server target/site
```

A cada alteração na `main`, o workflow `docs` publica o site no GitHub Pages.

## Desenvolvimento

Requer Java 21 e Maven. `mvn install` compila, testa e gera a referência de configuração.

## Segurança e mudanças

Para reportar uma vulnerabilidade, veja o [SECURITY.md](SECURITY.md). O que a suíte defende, e com que prova, está no [THREAT_MODEL.md](THREAT_MODEL.md). O histórico de versões está no [CHANGELOG.md](CHANGELOG.md).

*English: see [README.en.md](README.en.md).*

## Licença

Apache License 2.0.
