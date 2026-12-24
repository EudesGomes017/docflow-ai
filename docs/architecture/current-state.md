# Estado da arquitetura

## Implementação presente no monorepo

| Área | Evidência e documentação |
| --- | --- |
| Fundação Java | O [build Gradle](../../backend/build.gradle.kts) fixa a toolchain Java 25, Spring Boot 4.2.0 e Spring Modulith 2.2.0. A aplicação contém o módulo operacional. As [verificações arquiteturais](../../backend/src/test/java/br/com/docflow/ArchitectureTests.java) estabelecem as regras iniciais para a arquitetura hexagonal e fronteiras modulares. |
| Persistência | O [Compose](../../backend/infra/compose.yaml) configura PostgreSQL e pgvector. O [Liquibase](../../backend/src/main/resources/db/changelog/db.changelog-master.yaml) estrutura o schema inicial. Os [testes Testcontainers](../../backend/src/test/java/br/com/docflow/PostgresPersistenceTests.java) cobrem a inicialização, os privilégios, RLS com tabela de teste e a saúde do banco. |
| Contêineres | O [guia do back-end](../../backend/README.md) concentra o empacotamento Jib, operação via Compose e rede bridge. |
| Entrada Web local | O [perfil opcional `proxy`](../implementation/traefik.md) recebe HTTP em loopback no Traefik, roteia `/api` e readiness para o Spring Boot e mantém o fluxo direto disponível pelo Compose base. |
| Identidade local | O [perfil opcional `identity`](../implementation/zitadel-local.md) integra ZITADEL e Login V2 ao Traefik com banco e papel exclusivos na instância PostgreSQL existente. |
| Context7 | A [regra de desenvolvimento](../../AGENTS.md) define a consulta técnica e acrescenta fallback para fontes oficiais. A configuração e a credencial pertencem à instalação local do Codex. |
| Engenharia de entrega | O [guia de CI/CD](../devops/ci-cd.md) aponta para os workflows e a política de gates. A presença dos arquivos comprova a configuração versionável. A aprovação de um workflow exige evidência de execução no GitHub. |

A edição do PDF de arquitetura do back-end atualizada para Gradle Kotlin DSL não foi localizada. O build e o AGENTS.md são a referência de implementação para a escolha de Gradle. As verificações históricas estão nos registros das entregas correspondentes.

## Estados e evidências

| Componente | Estado e limite da evidência |
| --- | --- |
| Build, Actuator e segurança HTTP | **Validado** pelos relatórios locais de compilação e testes. A evidência de testes não inclui fluxos de autenticação. |
| Fronteira Modulith e arquitetura hexagonal | **Parcialmente implementado** como fundação. `operations` é verificado. Domínio, aplicação e portas dos módulos futuros ainda não existem. |
| PostgreSQL, pgvector, Liquibase e Testcontainers | **Validado** na suíte local. A RLS cobre uma fixture de teste. Uso em módulos reais permanece **planejado**. |
| Docker, Compose, Jib e rede | **Implementado** por configuração. Há TAR local e revisão estática documentada. O piloto de documentação não reexecutou os contêineres. |
| GitHub Actions | **Validado para `63e04f2`**. Os quatro jobs do [Back-end CI](https://github.com/EudesGomes017/docflow-ai/actions/runs/49050377803) passaram no push para `main` em 13/12/2026 (UTC). A validação de AUTH-001 e HARNESS-001 depende dos checks do respectivo PR. |
| Quality gate de vulnerabilidades | Os scans de dependências e da imagem Jib passaram em `63e04f2`. A adoção do [ZITADEL](../implementation/zitadel-local.md) fora do ambiente local permanece **bloqueada**. O Trivy 0.77.0 registrou 9 HIGH na API e 25 HIGH no Login V2, sem CRITICAL em ambas as imagens. |
| Agente, skill e handoff | **Validado** no piloto local, com leitura do material pelo handoff quando o sandbox do worker bloqueou acesso direto. |

## Planejamento

A integração OAuth2 e as sessões do aplicativo, os módulos de negócio Java, Angular, processamento documental e OCR, RAG, Web AI e entrega na AWS seguem nas especificações e no planejamento. A fundação de banco e os testes de isolamento usam uma tabela controlada. Políticas definitivas de tenant e autenticação acompanham seus módulos.
