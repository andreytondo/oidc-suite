# Changelog

Todas as mudanças relevantes deste projeto são registradas aqui.

O formato segue o [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto adota o [Versionamento Semântico](https://semver.org/lang/pt-BR/). Enquanto a versão principal for `0`, a API pode mudar entre versões menores.

## [Não lançado]

### Segurança
- Tokens Bearer emitidos pelo provedor para outro client eram aceitos. O tenant agora exige o `client-id` no `aud` (ou `providers.<id>.audience`).

### Adicionado
- Extensões `quarkus-oidc-suite-keycloak` e `quarkus-oidc-suite-entra`, com perfis `KEYCLOAK` e `ENTRA` no provedor falso.
- `OidcSuiteProvider.acceptsIssuer`, para provedores cujo emissor traz o _tenant_.
- `POST /auth/<provedor>/refresh` e `refresh_token` na resposta do `/token`.
- `nonce` no `/token` e `endpoints.token.require-nonce`.
- `quarkus.oidc-suite.govbr.api-timeout` e `GovBrApi` com timeout.
- Limite de requisições no `POST /auth/<provedor>/token` (`endpoints.token.rate-limit.*`).
- `exchange.timeout`, `exchange.retries` e `exchange.discovery-ttl` para a troca de `code`.
- `session-cookie.force-secure` e `session-cookie.same-site` para o cookie de sessão.
- `dev-services.token-lifetime` para simular tokens de vida curta.
- `user-cache-max-entries`.

### Alterado
- O cache de usuários descarta a entrada menos usada em vez de esvaziar tudo.
- O endpoint de token descoberto é renovado após `exchange.discovery-ttl`, e falhas do provedor respondem `502`.
- O provedor falso do gov.br não emite _refresh token_, como o serviço real.

## [0.1.0] - Primeira versão

### Adicionado
- Extensões `quarkus-oidc-suite-core`, `-google` e `-govbr` sobre o `quarkus-oidc`, com um tenant por provedor.
- Quatro fluxos: login no servidor, SPA com o servidor como BFF, SPA com Bearer e SPA que entrega `code` ou ID token ao backend.
- Credencial `oidc-session` ou `app-jwt`, este exigindo chave configurada em produção.
- Provedor Google: restrição de domínio (`hd`), Google Identity Services e acesso offline.
- Provedor gov.br: níveis e selos de confiabilidade, foto, empresas e logout centralizado.
- Pontos de extensão: `OidcSuiteUserResolver`, eventos CDI e provedores próprios.
- Dev Services com provedor falso, card no Dev UI e aplicação de demonstração.
- Documentação em português (Antora).

[Não lançado]: https://github.com/andreytondo/oidc-suite/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/andreytondo/oidc-suite/releases/tag/v0.1.0
