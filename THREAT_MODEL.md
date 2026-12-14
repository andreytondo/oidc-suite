# Modelo de ameaças

Este documento lista o que a suíte defende, contra quem e com que prova. Cada ameaça aponta para o teste que a cobre. Quando não há teste, está escrito: **sem teste automatizado**. Ele não substitui uma auditoria independente. Foi escrito por quem mantém o código, com os mesmos pontos cegos de quem o escreveu.

Veja também a página [Segurança](core/docs/modules/ROOT/pages/seguranca.adoc) (em inglês: [Security](core/docs/modules/en/pages/security.adoc)), que descreve o que a suíte garante e o que fica com a aplicação, e a [política de segurança](SECURITY.md).

## Ativos

| Ativo | Por que importa |
| --- | --- |
| `client-secret` do provedor | Quem o tem se passa pela aplicação junto ao provedor |
| Chave privada do `app-jwt` | Quem a tem emite tokens de qualquer usuário |
| Tokens do usuário (`access_token`, `refresh_token`, `app-jwt`, cookie de sessão) | Quem os tem age como o usuário |
| `OidcSuiteUser` (e-mail, CPF no gov.br, grupos) | Dado pessoal (LGPD) e base das decisões de autorização |
| Estado compartilhado (revogações, contadores, cache) | Decide se um token revogado volta a valer |

## Fronteiras de confiança

```
navegador / SPA ──(1)──► suíte (rotas /auth/*, recursos protegidos) ──(2)──► provedor de identidade
                                   │
                                   ├──(3)──► armazenamento (memória, Redis, ...)
                                   └──(4)──► Microsoft Graph (só no Entra)
```

1. Tudo que vem do cliente é hostil: corpo, cabeçalhos, tokens, parâmetros de redirecionamento.
2. O provedor é confiável para dizer quem é o usuário, e não para dizer quem somos. O `iss` de um token só escolhe qual provedor o verifica.
3. O armazenamento é confiável para disponibilidade, e só em parte para integridade (ver T20).
4. O Graph é chamado com o _access token_ do próprio usuário.

Fora do escopo: o `quarkus-oidc`, o Quarkus, a JVM, o provedor e o sistema operacional. Falhas neles se reportam aos respectivos projetos.

## Ameaças e defesas

### Tokens

| # | Ameaça | Defesa | Prova |
| --- | --- | --- | --- |
| T1 | Token sem assinatura (`alg=none`, em qualquer capitalização, ou sem o terceiro segmento) | O tenant só aceita as chaves do provedor ou do `app-jwt` | `TokenAttacksTest` (`aTokenThatNeedsNoSignatureIsRefused`, `aTokenWithoutItsSignatureIsRefused`, `anIdTokenThatNeedsNoSignatureCannotBeExchanged`); `BackChannelLogoutTest.aLogoutTokenThatNeedsNoSignatureIsRefused` |
| T2 | Confusão de algoritmo: `HS256/384/512` com a chave pública (ou o `client-secret`) como segredo | O algoritmo é fixado pelo tenant, não pelo cabeçalho do token | `TokenAttacksTest.aSymmetricAlgorithmKeyedWithThePublicKeyIsRefused`, `anIdTokenKeyedWithTheClientSecretIsRefused`; `BackChannelLogoutTest.aLogoutTokenKeyedWithTheClientSecretIsRefused` |
| T3 | Claims editados depois de assinar (`sub`, `groups`) | Verificação da assinatura | `TokenAttacksTest.editedClaimsDoNotKeepTheOriginalSignature`; `BackChannelLogoutTest.aTokenSignedByAnotherPartyIsRefused` |
| T4 | `kid` desconhecido, ausente, enorme ou com caminho | Só se aceitam as chaves listadas; o `kid` é a impressão digital da chave | `TokenAttacksTest.aKeyIdThatIsNotOursIsRefused`; `AppJwtRotationTest.tokensOfAnUnlistedKeyAreRejected`, `aTokenCannotClaimAnotherKeyIdToBeVerifiedWithIt` |
| T5 | Token assinado por chave própria, mas com o `iss` de um provedor | O `iss` só escolhe o tenant; a assinatura é verificada com as chaves daquele provedor | `TenantRoutingAbuseTest` |
| T6 | Token de outro client do mesmo provedor (confused deputy) | `aud` precisa conter o `client-id` (ou `audience`) | `AudienceTest`, `BearerAudienceTest`; `BackChannelLogoutTest.aLogoutTokenForAnotherClientIsRefused` |
| T7 | Token expirado | Validação de `exp` | `ExpiredIdTokenTest` |
| T8 | Repetição de um `id_token` de outro login | `nonce` conferido quando enviado, obrigatório com `require-nonce` | `NonceTest` |
| T9 | Token revogado continua valendo | Revogação por `jti` e por usuário, checada em cada requisição; **fail-closed** se o armazenamento falha | `AppJwtRevocationTest`; `BackChannelLogoutTest` (revoga só o usuário certo) |
| T10 | Chave de assinatura comprometida | Rotação sem derrubar sessões (`verification-key-locations`); JWKS publica só a chave pública | `AppJwtRotationTest`, `AppJwtJwksTest`. A **suíte não detecta** o comprometimento; o procedimento de troca está na documentação |

### Logout iniciado pelo provedor

| # | Ameaça | Defesa | Prova |
| --- | --- | --- | --- |
| T11 | Alguém forja um `logout_token` para deslogar um usuário (negação de serviço dirigida) | Assinatura, emissor, audiência, evento e `sub` obrigatórios; sem `nonce`; `id_token` não serve | `BackChannelLogoutTest` (forjado, outro emissor, outro client, com `nonce`, `id_token`) |
| T12 | Repetição do mesmo `logout_token` | `jti` de uso único no armazenamento | `BackChannelLogoutTest.aLogoutTokenWorksOnlyOnce`. Com armazenamento em memória e várias instâncias, a regra vale por instância (T19) |
| T13 | Inundar o endpoint (é público) ou forçar buscas de JWKS | Limite por endereço antes de ler o token; corpo máximo de 16 KiB; a busca de chaves por assinatura inválida acontece no máximo a cada 10 s | `BackChannelRateLimitTest`, `BackChannelLogoutTest.anOversizedBodyIsRefused`. O intervalo de 10 s **não tem teste automatizado** |

### Fluxos de login e redirecionamento

| # | Ameaça | Defesa | Prova |
| --- | --- | --- | --- |
| T14 | Redirecionamento aberto após o login | `redirect` só aceita caminhos próprios ou origens listadas | `EndpointsTest.loginIgnoresRedirectsToOtherSites`, `RedirectPolicyTest` |
| T15 | Código de autorização interceptado ou reutilizado | PKCE ligado por padrão; o `code` é de uso único e nunca é reenviado em nova tentativa | `EndpointsTest.usedCodeIsRejected`, `wrongVerifierIsRejected` |
| T16 | Cookie de sessão roubado por script ou enviado em HTTP | `HttpOnly` sempre, `Secure` por HTTPS ou `force-secure`, `SameSite=Lax` | `TenantConfigFactoryTest` (a configuração). **Não há teste ponta a ponta** dos atributos do cookie |
| T17 | Provedor lento ou fora do ar prende threads | _Timeout_ e número de tentativas limitados; falha vira `502` | `CodeExchangeTest` |

### Disponibilidade e estado compartilhado

| # | Ameaça | Defesa | Prova |
| --- | --- | --- | --- |
| T18 | Força bruta ou inundação de `/token` e `/refresh` | Limite por endereço em janela deslizante, corpo de 16 KiB | `TokenRateLimitTest`, `RateLimiterTest`, `TokenAttacksTest.anOversizedBodyIsRefusedBeforeItIsRead`. **Risco residual:** o endereço vem do proxy (`proxy-address-forwarding`); mal configurado, todos parecem um só cliente, ou um cliente forja o seu endereço |
| T19 | Revogação perdida: armazenamento em memória com várias instâncias, ou após reinício | Aviso na inicialização; com `store.require-shared=true` a aplicação nem inicia sem um armazenamento compartilhado; Redis ou armazenamento próprio resolve | `RequireSharedStoreTest`, `RedisSharedStateTest`. O aviso (sem a opção ligada) **não tem teste automatizado** |
| T20 | Quem escreve no Redis apaga revogações, zera contadores ou injeta um usuário no cache | Com `user-cache-encryption-keys`, o usuário injetado não decifra (a chave da entrada entra como dado associado) | `ValueCipherTest`, `RedisEncryptedCacheTest`. **Não protegido:** apagar revogações e contadores. Quem escreve no armazenamento deve ser tratado como quem controla a aplicação |
| T21 | Dado pessoal legível no Redis | Cifra do cache de usuários | `RedisEncryptedCacheTest`. Os dados continuam legíveis na memória da aplicação e nos logs que ela mesma escrever |
| T22 | Armazenamento fora do ar derruba o login | Limitador e cache falham abertos; revogação falha fechada | `RateLimiterTest.letsRequestsThroughWhenTheStoreFails`; `CustomStoreTest` |

### Outras

| # | Ameaça | Defesa | Prova |
| --- | --- | --- | --- |
| T23 | Provedor falso exposto em produção | Existe só como Dev Services e só sobe em dev e teste | **Sem teste automatizado** de que ele não sobe em produção (o Dev Services do Quarkus só atua em dev e teste). Não incluir o módulo `mock` na imagem de produção é **responsabilidade de quem implanta** |
| T24 | Grupos faltando por _overage_ do Entra viram acesso indevido | Sem o Graph, o login segue com `groups_overage=true` e **sem** os grupos, nunca com grupos presumidos | Testes do módulo Entra (`GroupOverageTest`, `GroupOverageUnavailableTest`) |
| T25 | Conta de convidado ou pessoal tratada como da organização | `account_type` e `tid` conferidos; `#EXT#` não vira e-mail | Testes do módulo Entra (`AccountTypesTest`, `TenantKindTest`) |
| T26 | Vazamento de detalhes internos em erros | Respostas `application/problem+json` genéricas | Cobertura parcial nos testes de endpoint. **Sem teste que varre todas as respostas de erro** |
| T27 | Dado pessoal em métricas e no health | Tags só com o id do provedor e um resultado curto | `MetricsTest` confere as métricas; que **nenhuma** tag carregue dado pessoal não é testado, só garantido pelo código |
| T28 | Dependências vulneráveis ou adulteradas | Dependabot diário (Maven e Actions); CodeQL (pela configuração padrão do GitHub no repositório), varredura de CVE nas dependências (OWASP `dependency-check`, falha a partir de CVSS 7) e SBOM CycloneDX por _build_, anexado a cada release (`.github/workflows/security.yml`) | Os workflows. O SBOM e o `dependency-check` rodaram no CI em 2026-12-14: nenhum artefato de _runtime_ tinha CVE com CVSS 7 ou mais. A varredura cobre só os artefatos de _runtime_; Testcontainers e o cliente administrativo do Keycloak (só de teste e de _build_) tinham CVEs e ficaram de fora de propósito. O scan roda na `main`, semanalmente, sob demanda e em PRs que alteram um `pom.xml` |

## O que este modelo não cobre

- Um atacante com execução de código na aplicação ou acesso ao `client-secret` e às chaves.
- Falhas de lógica na aplicação que usa a suíte (autorização, `OidcSuiteUserResolver`).
- Ataques de temporização e canais laterais. Nada foi medido.
- Fuzzing. Os testes cobrem os ataques conhecidos listados acima, não entradas aleatórias.
- Auditoria externa. Para uso em produção em serviços sensíveis, recomenda-se uma revisão independente de pelo menos `AppJwt`, `BackChannelLogout` e `CodeExchange`.

## Como manter

Toda mudança em `AppJwt`, `BackChannelLogout`, `CodeExchange`, `TokenHandler`, `RedirectPolicy`, `RateLimiter` ou `TenantConfigs` deve revisar a linha correspondente e acrescentar o teste que falta. Uma ameaça nova entra nesta tabela antes de ser corrigida, com a coluna "Prova" preenchida ou marcada como sem teste.
