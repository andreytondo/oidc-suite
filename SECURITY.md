# Política de segurança

*English below / em inglês mais abaixo.*

## Versões suportadas

Recebe correções de segurança apenas a última versão publicada. Enquanto a versão principal for `0`, não há suporte a versões anteriores.

## Como reportar uma vulnerabilidade

**Não abra uma issue pública.** Use o relato privado do GitHub:
<https://github.com/andreytondo/oidc-suite/security/advisories/new>

Inclua, se possível, a versão afetada, os passos para reproduzir e o impacto que você enxerga. Você receberá uma resposta em até 7 dias, e a correção e a divulgação são combinadas com quem reportou.

## Escopo

Vulnerabilidades no código deste repositório: roteamento de provedor, validação de tokens e audiência, redirecionamentos, troca de `code`, emissão, revogação e rotação do `app-jwt` (inclusive o JWKS), o logout iniciado pelo provedor (`backchannel-logout`), o armazenamento compartilhado (`OidcSuiteStore`, módulo Redis) e o provedor falso dos Dev Services. Falhas do `quarkus-oidc`, do Quarkus ou dos provedores de identidade devem ser reportadas aos respectivos projetos.

O provedor falso (`quarkus-oidc-suite-mock`) existe apenas para desenvolvimento e testes e nunca deve ser exposto em produção.

## Modelo de ameaças

O que a suíte defende, contra quem e com que prova (ou sem ela) está em [THREAT_MODEL.md](THREAT_MODEL.md).

## Configuração segura

As garantias da suíte e o que fica a cargo da aplicação estão descritos na página [Segurança](core/docs/modules/ROOT/pages/seguranca.adoc) da documentação.

---

# Security policy

## Supported versions

Only the latest published version receives security fixes.

## How to report a vulnerability

**Do not open a public issue.** Use GitHub's private reporting:
<https://github.com/andreytondo/oidc-suite/security/advisories/new>

Include, if possible, the affected version, the steps to reproduce and the impact you see. You will get an answer within 7 days, and the fix and disclosure are agreed with whoever reported it.

## Scope

Vulnerabilities in this repository's code: provider routing, token and audience validation, redirects, the `code` exchange, issuance, revocation and rotation of the `app-jwt` (including the JWKS), provider-initiated logout (`backchannel-logout`), the shared store (`OidcSuiteStore`, Redis module) and the Dev Services fake provider. Flaws in `quarkus-oidc`, Quarkus or the identity providers should be reported to their respective projects.

The fake provider (`quarkus-oidc-suite-mock`) exists only for development and tests and must never be exposed in production.

## Threat model

What the suite defends against, and with what proof (or without it), is in [THREAT_MODEL.en.md](THREAT_MODEL.en.md).

## Secure configuration

The suite's guarantees and what is left to the application are described on the [Security](core/docs/modules/en/pages/security.adoc) page of the documentation.
