# Estado da arquitetura

## Implementação presente no monorepo

| Área | Evidência e documentação |
| --- | --- |
| Fundação Java | O [build Gradle](../../backend/build.gradle.kts) fixa a toolchain Java 25, Spring Boot 4.2.0 e Spring Modulith 2.2.0. A aplicação contém o módulo operacional. As [verificações arquiteturais](../../backend/src/test/java/br/com/docflow/ArchitectureTests.java) estabelecem as regras iniciais para a arquitetura hexagonal e fronteiras modulares. |
| Persistência | O [Compose](../../backend/infra/compose.yaml) configura PostgreSQL e pgvector. O [Liquibase](../../backend/src/main/resources/db/changelog/db.changelog-master.yaml) estrutura o schema inicial. Os [testes Testcontainers](../../backend/src/test/java/br/com/docflow/PostgresPersistenceTests.java) cobrem a inicialização, os privilégios, RLS com tabela de teste e a saúde do banco. |
| Contêineres | O [guia do back-end](../../backend/README.md) concentra o empacotamento Jib, operação via Compose e rede bridge. |
| Entrada Web local | O [perfil opcional `proxy`](../implementation/traefik.md) recebe HTTP em loopback no Traefik, roteia `/api` e readiness para o Spring Boot e mantém o fluxo direto disponível pelo Compose base. |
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
| GitHub Actions | **Implementado com validação pendente** em execução hospedada. Os YAML e a validação local não comprovam execução no GitHub. |
| Quality gate de vulnerabilidades | **Bloqueado** na avaliação local registrada pelo Trivy. O estado de uma execução hospedada permanece pendente de verificação. |
| Agente, skill e handoff | **Validado** no piloto local, com leitura do material pelo handoff quando o sandbox do worker bloqueou acesso direto. |

## Planejamento

ZITADEL, módulos de negócio Java, Angular, processamento documental e OCR, RAG, Web AI e entrega na AWS seguem nas especificações e no planejamento. A fundação de banco e os testes de isolamento usam uma tabela controlada. Políticas definitivas de tenant e autenticação acompanham seus módulos.
