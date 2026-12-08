# Google Jib no back-end

| Campo | Valor |
| --- | --- |
| Registro | DOC-001 |
| Data | 2026-12-08 |
| Estado | Configuração implementada |
| Escopo | Construção da imagem do back-end e execução local com Docker Compose |

O Google Jib é o construtor oficial da imagem do back-end. O build Gradle Kotlin DSL declara o plugin Jib `3.5.5`, usa a toolchain Java 25 e configura o empacotamento em modo `exploded`. O perfil `backend` do Docker Compose referencia a imagem local `docflow-backend:0.1.0-SNAPSHOT` por padrão. O guia do back-end reúne os comandos de operação e o guia de CI/CD descreve o fluxo de integração. [Build Gradle](../../backend/build.gradle.kts) · [Docker Compose](../../backend/infra/compose.yaml) · [Guia do back-end](../../backend/README.md) · [Guia de CI/CD](../devops/ci-cd.md)

## Fluxo local configurado

```mermaid
flowchart LR
    A["Build Gradle Kotlin DSL"] --> B["Tarefa jibDockerBuild"]
    B --> C["Imagem no Docker local"]
    C --> D["Docker Compose com perfil backend"]
    D --> E["Back-end na rede docflow-network"]
    E --> F["PostgreSQL pelo DNS do Compose"]
    D --> G["Verificação HTTP de prontidão"]
```

A tarefa `jibDockerBuild` gera a imagem no Docker local. O Compose seleciona a tag por `DOCFLOW_BACKEND_TAG`, com `0.1.0-SNAPSHOT` como valor padrão. Na rede `docflow-network`, o back-end se conecta ao PostgreSQL pelo nome de serviço `postgres`. A publicação local das portas do back-end e do PostgreSQL usa `127.0.0.1`. O Compose consulta `/actuator/health/readiness` para verificar a prontidão do back-end. [Build Gradle](../../backend/build.gradle.kts) · [Docker Compose](../../backend/infra/compose.yaml)

## Controles configurados

| Controle | Configuração observada |
| --- | --- |
| Imagem base | Eclipse Temurin Java 25 JRE, variante `noble`, fixada por digest no Gradle |
| Identidade do processo | Usuário e grupo `10001:10001` na imagem |
| Restrições do contêiner | Sistema de arquivos raiz somente leitura e `no-new-privileges` no Compose |
| Timezone | JVM em UTC por `-Duser.timezone=UTC` |
| Memória | Heap máximo da JVM de `384m` e limite de memória do contêiner do back-end de `768m` |
| Registry | Registries inseguros desabilitados e destino explícito por `-Djib.to.image` para a tarefa `jib`. A publicação exige autorização explícita. |

[Build Gradle](../../backend/build.gradle.kts) · [Docker Compose](../../backend/infra/compose.yaml)

## Evidências e limitações

Os trechos do Gradle e do Compose fornecidos no handoff mostram a correspondência entre a tag gerada por padrão e a tag usada pelo Compose, os controles do contêiner e a configuração da consulta de prontidão.

A política de execução da sessão bloqueou a leitura direta do workspace. O repositório local estava sem commits, conforme o handoff. O piloto não reexecutou testes do produto, a construção da imagem ou a inicialização do Compose. A resposta do endpoint de prontidão, a disponibilidade da imagem base pelo digest, a publicação em registry, a execução na AWS e o OCR ficaram sem verificação. Os links relativos foram revisados com base na estrutura informada. A existência dos destinos e a renderização do Mermaid ficaram sem validação direta.
