# Quarkus OIDC Suite

Login com provedores OpenID Connect para aplicações Quarkus, construído sobre o `quarkus-oidc`. Um núcleo cuida do que se repete em todo projeto (rotas de login, usuário unificado, eventos, pontos de extensão) e cada provedor é uma extensão que você adiciona se precisar.

| Módulo | Para que serve |
|---|---|
| `quarkus-oidc-suite-core` | Núcleo. Já atende qualquer provedor OpenID Connect só com configuração. |
| `quarkus-oidc-suite-google` | Google: restrição de domínio, Google Identity Services e acesso offline. |
| `quarkus-oidc-suite-govbr` | gov.br: CPF, nível e selos da conta, foto e empresas. |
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
- Pontos de extensão: resolvers de usuário, eventos CDI e provedores próprios.
- Dev Services (provedor falso) e card no Dev UI.

## Demonstração

```bash
mvn -Pdemo install -DskipTests
mvn -Pdemo -pl demo quarkus:dev
```

Abra `http://localhost:8080`.

## Documentação

A documentação em português está em `core/docs`, `google/docs` e `govbr/docs` (Antora). Para gerar o site localmente:

```bash
npm install
npm run docs
npx http-server target/site
```

A cada alteração na `main`, o workflow `docs` publica o site no GitHub Pages.

## Desenvolvimento

Requer Java 21 e Maven. `mvn install` compila, testa e gera a referência de configuração.

## Licença

Apache License 2.0.
