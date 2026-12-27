# Documentação técnica do DocFlow AI

Comece pelo [inventário do repositório](project-structure.md), depois consulte o estado arquitetural e os guias de execução e testes. O código e as configurações são a referência para o que existe. Os relatórios locais registram resultados históricos, enquanto as especificações dos módulos futuros representam planejamento.

- [Arquitetura atual e componentes planejados](architecture/current-state.md)
- [Catálogo de padrões e princípios de design](architecture/design-patterns.md)
- [ADR 0001 · Orquestração da documentação com Codex](adr/0001-codex-documentation-agent.md)
- [ADR 0002 · Traefik como entrada HTTP local](adr/0002-traefik-local-ingress.md)
- [ADR 0003 · ZITADEL local com PostgreSQL compartilhado](adr/0003-zitadel-local.md)
- [Operação dos agentes de desenvolvimento](ai/documentation-agents.md)
- [Casos e critérios de avaliação do agente](ai/agent-evals/documentation-agent.md)
- [Casos de avaliação da skill de design](ai/agent-evals/software-design-patterns.md)
- [DOC-001 · Empacotamento Java com Google Jib](implementation/google-jib.md)
- [INFRA-003-FIX · Traefik e HTTP local](implementation/traefik.md)
- [AUTH-001 · ZITADEL local](implementation/zitadel-local.md)
- [AUTH-003 · Cliente OIDC no Spring Security](implementation/spring-oidc.md)
- [Back-end, banco e execução local](../backend/README.md)
- [Back-end · build, arquitetura e configuração](backend/runtime.md)
- [Banco de dados · persistência e isolamento](database/persistence.md)
- [Docker, Compose e infraestrutura local](devops/local-infrastructure.md)
- [Segurança e testes implementados](testing/security-and-tests.md)
- [CI/CD, segurança da cadeia e entrega futura](devops/ci-cd.md)
- [Política de segurança](../SECURITY.md)

Registre decisões em `adr/` e entregas relevantes em `implementation/`. Use `architecture/` para especificações consolidadas. Expanda `backend/`, `frontend/`, `database/`, `security/`, `devops/`, `ai/`, `api/` e `testing/` conforme houver conteúdo próprio. Os guias atuais concentram as instruções por assunto e os PDFs arquiteturais permanecem em seu local original.
