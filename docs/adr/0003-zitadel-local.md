# ADR 0003 — ZITADEL local com PostgreSQL compartilhado

- Status: Accepted
- Data: 2026-12-20
- Tarefa: AUTH-001

## Contexto

O ambiente Windows com WSL2 e 8 GB de RAM precisa de um provedor de identidade para validar o console e o issuer local.

## Decisão

Executar ZITADEL e Login V2 em um perfil Compose opcional. Reutilizar o servidor PostgreSQL com banco e papel exclusivos. O Traefik publica HTTP em loopback e usa h2c para a API. O provisionamento administrativo roda em um serviço pontual. As redes internas separam o acesso de borda do banco.

## Alternativas

Uma instância PostgreSQL separada isolaria mais recursos e o ciclo de vida, com custo de memória e manutenção adicionais.

## Consequências

O compartilhamento reduz esse custo e exige preservar a separação de papéis, bancos e redes. O HTTP simplifica o desenvolvimento local com dados sintéticos. A implantação remota exige aprovação dos gates das imagens e decisão de TLS e issuer próprios.

## Referências

- [Implementação e validação AUTH-001](../implementation/zitadel-local.md)
- [PostgreSQL para ZITADEL](https://zitadel.com/docs/self-hosting/manage/database)
