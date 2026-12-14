# Política de segurança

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
