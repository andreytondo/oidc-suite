# Changelog

Todas as mudanças relevantes deste projeto são registradas aqui.

O formato segue o [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto adota o [Versionamento Semântico](https://semver.org/lang/pt-BR/).

## [Não lançado]

## [1.0.0] - 2026-12-14

Primeira versão publicada. A `0.1.0` abaixo nunca foi lançada, e o seu conteúdo está incluído aqui.

### Segurança
- O limite de requisições passa a usar janela deslizante: não é mais possível gastar o limite no fim de uma janela e de novo no começo da seguinte.
- Tokens Bearer emitidos pelo provedor para outro client eram aceitos. O tenant agora exige o `client-id` no `aud` (ou `providers.<id>.audience`).

### Adicionado
- Documentação em inglês (módulo `en` de cada componente do site, `README.en.md` e `THREAT_MODEL.en.md`), e as páginas dos provedores passam a incluir a referência de configuração.
- O motivo da recusa de um `logout_token` vai ao log em nível `debug`.
- CI de segurança: varredura de dependências (OWASP `dependency-check`) e SBOM CycloneDX, que também vai anexado a cada release.
- `store.require-shared`: com a opção ligada, a aplicação não inicia se o estado ficaria na memória da instância.
- `THREAT_MODEL.md` e testes de ataques a JWT (`alg=none`, confusão de algoritmo, `kid` forjado, claims editados, corpo grande) no `app-jwt`, no `/token` e no `backchannel-logout`. Nenhum dos testes encontrou falha.
- `user-cache-encryption-keys`: o cache de usuários é cifrado (AES-256-GCM, com troca de chave) antes de chegar ao armazenamento compartilhado.
- `backchannel-logout` com limite de requisições próprio (`endpoints.backchannel-logout.rate-limit.*`) e aviso na inicialização, em produção, quando o `app-jwt` usa o armazenamento em memória.
- Extensão `quarkus-oidc-suite-observability`: métricas Micrometer (`oidc.suite.*`) e o grupo de saúde `/q/health/group/oidc-suite`. O núcleo ganhou `OidcSuiteObserver`, e `TokenHandler` passa a publicar `LoginSucceeded` e `TokensRefreshed`.
- Extensões `quarkus-oidc-suite-okta`, `-auth0` e `-cognito`, com perfis `OKTA`, `AUTH0` e `COGNITO` no provedor falso, e o utilitário `Claims`, para extensões lerem claims de lista.
- Entra: _group overage_ (mais de 200 grupos) resolvido pelo Microsoft Graph, atributo `account_type` (`organizational`, `personal`, `guest`) e `tenant=consumers`/`organizations` que separam contas pessoais das de trabalho. O `preferred_username` de convidados (`#EXT#`) deixa de ser tomado como e-mail.
- `POST /auth/<provedor>/backchannel-logout`: o logout iniciado pelo provedor revoga na hora os tokens `app-jwt` do usuário. O `logout_token` é verificado (assinatura, emissor, audiência, evento, sem `nonce`) e aceito uma só vez.
- Extensão `quarkus-oidc-suite-redis`: o estado compartilhado no Redis, testado contra um Redis real.
- `OidcSuiteStore`: interface do estado compartilhado (cache de usuários, limite de requisições e revogações). Um bean da aplicação, por exemplo sobre Redis, substitui o armazenamento em memória.
- `app-jwt`: `kid` (impressão digital RFC 7638) e `jti` em cada token, `GET /auth/.well-known/jwks.json` e `verification-key-locations`, para trocar a chave sem derrubar sessões.
- `POST /auth/logout`, que revoga o token da aplicação, ou todos os do usuário com `?all=true`.
- `sign-key-location` e `verification-key-locations` também aceitam caminhos de arquivo.
- `store.max-entries`, o limite do armazenamento em memória.
- Extensões `quarkus-oidc-suite-keycloak` e `quarkus-oidc-suite-entra`, com perfis `KEYCLOAK` e `ENTRA` no provedor falso.
- `OidcSuiteProvider.acceptsIssuer`, para provedores cujo emissor traz o _tenant_.
- `POST /auth/<provedor>/refresh` e `refresh_token` na resposta do `/token`.
- `nonce` no `/token` e `endpoints.token.require-nonce`.
- `quarkus.oidc-suite.govbr.api-timeout` e `GovBrApi` com timeout.
- Limite de requisições no `POST /auth/<provedor>/token` (`endpoints.token.rate-limit.*`).
- `exchange.timeout`, `exchange.retries` e `exchange.discovery-ttl` para a troca de `code`.
- `session-cookie.force-secure` e `session-cookie.same-site` para o cookie de sessão.
- `dev-services.token-lifetime` para simular tokens de vida curta.

### Alterado
- O `groupId` passa a ser `io.github.andreytondo.oidcsuite` (era `com.github.andreytondo.oidcsuite`), o namespace aceito pelo Maven Central. Os pacotes Java não mudam.
- O cache de usuários, o limite de requisições e as revogações usam o `OidcSuiteStore`. Uma falha do armazenamento não impede o login: o cache vira um _miss_ e o limite deixa a requisição passar, mas a checagem de revogação recusa o token.
- O armazenamento em memória descarta primeiro as entradas expiradas e depois a menos usada, em vez de esvaziar tudo.
- O endpoint de token descoberto é renovado após `exchange.discovery-ttl`, e falhas do provedor respondem `502`.
- O provedor falso do gov.br não emite _refresh token_, como o serviço real.

## [0.1.0] - Primeira versão (nunca publicada)

### Adicionado
- Extensões `quarkus-oidc-suite-core`, `-google` e `-govbr` sobre o `quarkus-oidc`, com um tenant por provedor.
- Quatro fluxos: login no servidor, SPA com o servidor como BFF, SPA com Bearer e SPA que entrega `code` ou ID token ao backend.
- Credencial `oidc-session` ou `app-jwt`, este exigindo chave configurada em produção.
- Provedor Google: restrição de domínio (`hd`), Google Identity Services e acesso offline.
- Provedor gov.br: níveis e selos de confiabilidade, foto, empresas e logout centralizado.
- Pontos de extensão: `OidcSuiteUserResolver`, eventos CDI e provedores próprios.
- Dev Services com provedor falso, card no Dev UI e aplicação de demonstração.
- Documentação em português (Antora).

[Não lançado]: https://github.com/andreytondo/oidc-suite/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/andreytondo/oidc-suite/releases/tag/v1.0.0
