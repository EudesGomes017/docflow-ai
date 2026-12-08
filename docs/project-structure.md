# Estrutura do projeto

Inventário dos arquivos candidatos a versionamento em 2026-12-08. A lista veio do índice Git e dos arquivos locais elegíveis. O Git local ainda está sem commits. A árvore inclui os documentos desta consolidação.

```text
docFlowIA/
├── .semgrep.yml
├── .gitleaks.toml
├── .gitignore
├── .github/
│   ├── ISSUE_TEMPLATE/
│   │   ├── bug_report.yml
│   │   └── feature_request.yml
│   ├── PULL_REQUEST_TEMPLATE.md
│   ├── ci/
│   │   ├── check-compose.py
│   │   ├── check-docs.py
│   │   └── validate.sh
│   ├── dependabot.yml
│   └── workflows/
│       ├── backend-ci.yml
│       └── container-ci.yml
├── .gitattributes
├── .editorconfig
├── .codex/
│   └── agents/
│       └── documentation_agent.toml
├── .agents/
│   └── skills/
│       └── technical-documentation/
│           ├── SKILL.md
│           ├── assets/
│           │   ├── adr-template.md
│           │   ├── handoff-template.md
│           │   └── implementation-template.md
│           └── references/
│               └── documentation-standard.md
├── AGENTS.md
├── CONTRIBUTING.md
├── README.md
├── SECURITY.md
├── backend/
│   ├── .gitignore
│   ├── .gitattributes
│   ├── README.md
│   ├── build.gradle.kts
│   ├── gradle.properties
│   ├── gradle/
│   │   └── wrapper/
│   │       ├── gradle-wrapper.jar
│   │       └── gradle-wrapper.properties
│   ├── gradlew
│   ├── gradlew.bat
│   ├── infra/
│   │   ├── .env.example
│   │   ├── compose.yaml
│   │   └── postgres/
│   │       └── 10-docflow-bootstrap.sh
│   ├── settings.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   │   └── br/
│       │   │       └── com/
│       │   │           └── docflow/
│       │   │               ├── DocFlowApplication.java
│       │   │               └── operations/
│       │   │                   ├── infrastructure/
│       │   │                   │   └── web/
│       │   │                   │       └── HttpSecurityConfiguration.java
│       │   │                   └── package-info.java
│       │   └── resources/
│       │       ├── application-local.yml
│       │       ├── application-persistence.yml
│       │       ├── application-prod.yml
│       │       ├── application-test.yml
│       │       ├── application.yml
│       │       └── db/
│       │           └── changelog/
│       │               ├── changes/
│       │               │   ├── 001-application-schema.yaml
│       │               │   └── 002-vector-extension.yaml
│       │               └── db.changelog-master.yaml
│       └── test/
│           └── java/
│               └── br/
│                   └── com/
│                       └── docflow/
│                           ├── ArchitectureTests.java
│                           ├── DocFlowApplicationTests.java
│                           └── PostgresPersistenceTests.java
└── docs/
    ├── README.md
    ├── adr/
    │   └── 0001-codex-documentation-agent.md
    ├── ai/
    │   ├── agent-evals/
    │   │   └── documentation-agent.md
    │   └── documentation-agents.md
    ├── architecture/
    │   └── current-state.md
    ├── backend/
    │   └── runtime.md
    ├── database/
    │   └── persistence.md
    ├── devops/
    │   ├── ci-cd.md
    │   └── local-infrastructure.md
    ├── implementation/
    │   └── google-jib.md
    ├── project-structure.md
    └── testing/
        └── security-and-tests.md
```

## Responsabilidade por pasta

A responsabilidade abaixo é funcional e orienta quem revisa mudanças, sem presumir equipes formalmente atribuídas. As regras da pasta valem para suas subpastas e arquivos salvo indicação específica.

| Pasta e subpastas | Manutenção, relações e uso |
| --- | --- |
| Raiz | Mantenedor do projeto. Reúne regras, entrada do monorepo, contribuição, segurança e convenções Git. Mudanças afetam todas as áreas. |
| `.agents/skills/technical-documentation/` | Responsável pela documentação com revisão do orquestrador. `assets/` contém modelos e `references/` orientação sob demanda. Os recursos dão suporte ao `SKILL.md`. |
| `.codex/agents/` | Mantenedor do fluxo Codex. Registra o papel local do projeto. A exceção Git inclui somente o agente autorizado, sem trazer preferências e credenciais. |
| `.github/` | Mantenedor de CI e segurança. `workflows/` orquestra jobs, `ci/` implementa verificações e `ISSUE_TEMPLATE/` padroniza entradas. Ações e scanners exigem revisão de mudanças e versões. |
| `backend/` e `gradle/wrapper/` | Mantenedor Java/build. DSL e Wrapper sustentam o desenvolvimento e CI. A distribuição e o checksum devem evoluir juntos. |
| `backend/infra/` e `postgres/` | Mantenedor de infraestrutura e persistência. Compose coordena serviços, rede e volume. A subpasta PostgreSQL contém o bootstrap do volume vazio. |
| `backend/src/main/java/` | Mantenedor Java. As pastas `br/com/docflow` materializam o pacote raiz. `operations/infrastructure/web` contém a segurança HTTP operacional. Preserve as fronteiras de domínio, aplicação e adaptadores ao expandir. |
| `backend/src/main/resources/` | Mantenedores Java e banco. Perfis configuram execução. `db/changelog/changes` contém unidade de evolução do schema e o mestre controla ordem. |
| `backend/src/test/java/` | Mantenedor Java e qualidade. O pacote espelha a raiz de produção. Os testes complementam a CI e o controle de cobertura. |
| `docs/` | Responsável técnico do assunto com revisão do mantenedor. `architecture` consolida, `adr` registra decisões, `implementation` registra entregas, `backend`, `database`, `devops`, `ai` e `testing` guardam guias por área. `ai/agent-evals` serve à avaliação de documentação. |

## O que entra no Git

Os arquivos da árvore devem ser versionados, incluindo os scripts e o JAR oficial do Wrapper, os exemplos vazios de ambiente e os Markdown. Exclua `.git/`, `.gradle/`, `build/`, caches Jib, dependências baixadas, relatórios, imagens e TARs, dados de volumes, IDE pessoal, dumps, segredos e documentos privados. Leia `.gitignore` antes de adicionar arquivos. Os PDFs de arquitetura preservados estão na pasta acima da raiz do monorepo e não integram este inventário Git.

## Inventário de arquivos

### Agentes e skills

| Caminho | Função, mudança e cuidado |
| --- | --- |
| `.agents/skills/technical-documentation/SKILL.md` | Entrada da skill e roteiro de seleção de recursos. Atualizar quando o fluxo mudar. |
| `.agents/skills/technical-documentation/assets/adr-template.md` | Modelo de decisão. Adaptar quando os requisitos de ADR mudarem. |
| `.agents/skills/technical-documentation/assets/handoff-template.md` | Contrato entre orquestrador e worker. Atualizar produtores e consumidores juntos. |
| `.agents/skills/technical-documentation/assets/implementation-template.md` | Modelo de registro de implementação. Evitar exigir seções irrelevantes. |
| `.agents/skills/technical-documentation/references/documentation-standard.md` | Detalha destino, rastreabilidade e critérios de qualidade. É aberto quando o trabalho precisar desses padrões. |
| `.codex/agents/documentation_agent.toml` | Define o papel de documentação para sessões Codex. Revisar junto do escopo e guardrails. |

### Raiz

| Caminho | Função, mudança e cuidado |
| --- | --- |
| `.editorconfig` | Formatação por tipo de arquivo. Evitar mudanças que gerem ruído ou quebrem scripts. |
| `.gitattributes` | Normalização Git de texto, LF de shell e identificação de JAR. Preservar scripts Linux. |
| `.gitignore` | Exclui segredos, artefatos, IDE e estado local. Preservar as exceções do exemplo de ambiente e agente versionável. |
| `.gitleaks.toml` | Regras de segredos e exceções restritas para fixtures. Revisar sem suprimir achados reais. |
| `.semgrep.yml` | Regras de segurança estática para código Java. Refinar com casos concretos e revisar falsos negativos. |
| `AGENTS.md` | Regras de arquitetura, segurança, MCP e orquestração. Rever ao mudar uma decisão permanente. |
| `CONTRIBUTING.md` | Fluxo de contribuição, branches, squash, Conventional Commits e SemVer. Ajustar com a política do projeto. |
| `README.md` | Entrada do monorepo. Atualizar quando a navegação ou o primeiro passo mudar. |
| `SECURITY.md` | Canal e tratamento de vulnerabilidades. Rever com changes de comunicação ou resposta a incidentes. |

### GitHub e CI

| Caminho | Função, mudança e cuidado |
| --- | --- |
| `.github/ISSUE_TEMPLATE/bug_report.yml` | Formulário de defeitos com contexto e reprodução. Evitar coleta de dados sensíveis. |
| `.github/ISSUE_TEMPLATE/feature_request.yml` | Formulário de propostas com contexto e benefício. Atualizar quando o processo de triagem mudar. |
| `.github/PULL_REQUEST_TEMPLATE.md` | Checklist e contexto da revisão. Conservar a exigência de evidências. |
| `.github/ci/check-compose.py` | Examina JSON já resolvido pelo Compose. Atualizar em mudanças autorizadas de rede, exposição ou serviços. |
| `.github/ci/check-docs.py` | Valida referências locais, cercas Markdown, índice e ADRs. Não trata o parser Mermaid como disponível. |
| `.github/ci/validate.sh` | Orquestra verificações determinísticas no runner Linux. Rever se o layout ou os gates mudarem. |
| `.github/dependabot.yml` | Agenda e agrupamento de PRs de dependências. Revisar ao incorporar outro ecossistema. |
| `.github/workflows/backend-ci.yml` | Entrada da CI com validação, análise de código e build. Preservar gates, permissões e fixação de actions. |
| `.github/workflows/container-ci.yml` | Workflow reutilizável de Jib e análise do TAR. Manter dependência dos gates do commit. |

### Back-end · build e infraestrutura

| Caminho | Função, mudança e cuidado |
| --- | --- |
| `backend/.gitattributes` | Normaliza o bootstrap shell para LF. Evita erros do interpretador Linux. |
| `backend/.gitignore` | Exclui o ambiente local da infraestrutura e saídas do Gradle no back-end. |
| `backend/README.md` | Manual operacional do back-end. Atualizar com mudanças de perfil, Compose ou comandos. |
| `backend/build.gradle.kts` | Toolchain, plugins, dependências, cobertura e Jib. Atualizar de forma coordenada e compatível com BOMs. |
| `backend/gradle.properties` | Limites do Gradle local e encoding. Ajustar conforme memória ou paralelismo medido. |
| `backend/gradle/wrapper/gradle-wrapper.jar` | Bootstrap binário versionado por exceção. Atualizar somente com o Wrapper oficial e seu checksum. |
| `backend/gradle/wrapper/gradle-wrapper.properties` | URL, checksum, timeout e cache da distribuição. Atualizar com os demais arquivos do Wrapper. |
| `backend/gradlew` | Entrada do Wrapper em Unix. Preservar LF e execução no runner. |
| `backend/gradlew.bat` | Entrada do Wrapper no Windows. Atualizar em conjunto com o Wrapper. |
| `backend/infra/.env.example` | Nomes de variáveis e exemplos sem credenciais. Atualizar quando o contrato do Compose mudar. |
| `backend/infra/compose.yaml` | Definição local de serviços, rede, volume e saúde. Validar mudanças com a política de infraestrutura. |
| `backend/infra/postgres/10-docflow-bootstrap.sh` | Provisionamento inicial de papéis e extensão. Mudanças não são reaplicadas ao volume existente. |
| `backend/settings.gradle.kts` | Nome do build Gradle. Mudanças afetam nome dos artefatos e integrações. |

### Back-end · fontes e testes

| Caminho | Função, mudança e cuidado |
| --- | --- |
| `backend/src/main/java/br/com/docflow/DocFlowApplication.java` | Ponto `main` da aplicação. Revisar autoconfiguração e seu impacto na inicialização. |
| `backend/src/main/java/br/com/docflow/operations/infrastructure/web/HttpSecurityConfiguration.java` | Cadeia HTTP que libera probes e nega o restante. Nova rota pública exige revisão de segurança. |
| `backend/src/main/java/br/com/docflow/operations/package-info.java` | Metadata do módulo operations e dependências permitidas. Conservar as fronteiras. |
| `backend/src/main/resources/application-local.yml` | Ajustes de execução local. Rever se mudar porta ou comportamento de diagnóstico. |
| `backend/src/main/resources/application-persistence.yml` | Propriedades JDBC, Hikari, JPA, Liquibase e readiness do banco. Rever isolamento, timeouts e escopos. |
| `backend/src/main/resources/application-prod.yml` | TLS do pool, Actuator dedicado e logs ECS. Revisar com controles de implantação. |
| `backend/src/main/resources/application-test.yml` | Porta aleatória, pool unitário e logs de teste. Preservar a capacidade de provar reuso da conexão. |
| `backend/src/main/resources/application.yml` | Configuração comum, grupos de perfil e probes. Evitar segredos e detalhes de erros. |
| `backend/src/main/resources/db/changelog/changes/001-application-schema.yaml` | Cria o schema app e concede uso. Preserve o identificador após aplicação. |
| `backend/src/main/resources/db/changelog/changes/002-vector-extension.yaml` | Verifica schema da extensão e instala idempotentemente. Preserve o histórico após aplicação. |
| `backend/src/main/resources/db/changelog/db.changelog-master.yaml` | Inclui migrations em ordem. Acrescentar novos changesets sem reordenar os já aplicados. |
| `backend/src/test/java/br/com/docflow/ArchitectureTests.java` | Verifica operações e regras de fronteira com Modulith/ArchUnit. Expandir com módulos reais. |
| `backend/src/test/java/br/com/docflow/DocFlowApplicationTests.java` | Testa respostas HTTP e negação padrão no perfil test. Atualizar com o contrato operacional. |
| `backend/src/test/java/br/com/docflow/PostgresPersistenceTests.java` | Testa migrations, privilégios, vetores, RLS e probes em PostgreSQL descartável. |

### Guias e registros

| Caminho | Função, mudança e cuidado |
| --- | --- |
| `docs/README.md` | Índice canônico. Incluir cada novo guia ou registro versionado. |
| `docs/adr/0001-codex-documentation-agent.md` | ADR da orquestração Codex. Usar ADR sucessor quando a decisão mudar. |
| `docs/ai/agent-evals/documentation-agent.md` | Casos, rubrica e resultado do piloto. Acrescentar apenas avaliações observadas. |
| `docs/ai/documentation-agents.md` | Modo de operação e limites da delegação. Alinhar com AGENTS.md. |
| `docs/architecture/current-state.md` | Mapa do implementado e planejado. Atualizar quando a fronteira do produto mudar. |
| `docs/backend/runtime.md` | Guia didático do build, código e perfis. Atualizar com o comportamento do back-end. |
| `docs/database/persistence.md` | Guia de schemas, papéis, migrations e transações. Atualizar com mudanças de banco. |
| `docs/devops/ci-cd.md` | Fluxo, gates, comandos e implantação futura. Atualizar a partir dos workflows. |
| `docs/devops/local-infrastructure.md` | Guia da topologia local, variáveis e ciclo de vida. Atualizar com o Compose. |
| `docs/implementation/google-jib.md` | Registro DOC-001 e evidência do piloto. Preservar o contexto histórico. |
| `docs/project-structure.md` | Inventário e critérios de manutenção. Atualizar ao mudar a estrutura relevante. |
| `docs/testing/security-and-tests.md` | Controles, suíte e leitura de relatórios. Separar evidência histórica de nova execução. |

## Percurso de entrada

Comece pelo [índice](README.md) e pelo [estado arquitetural](architecture/current-state.md). Use o [README do back-end](../backend/README.md) para iniciar localmente e a [CI/CD](devops/ci-cd.md) para interpretar os gates. Para atualizar o inventário, execute `git ls-files --cached --others --exclude-standard` na raiz e confronte a saída com as exclusões.

[Layout convencional Java do Gradle](https://docs.gradle.org/current/userguide/java_plugin.html) · [gitignore](https://git-scm.com/docs/gitignore)
