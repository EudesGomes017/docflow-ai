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
| Imagem base | Eclipse Temurin Java 25 JRE, variante `ubi10-minimal`, fixada por digest no Gradle |
| Identidade do processo | Usuário e grupo `10001:10001` na imagem |
| Restrições do contêiner | Sistema de arquivos raiz somente leitura e `no-new-privileges` no Compose |
| Timezone | JVM em UTC por `-Duser.timezone=UTC` |
| Memória | Heap máximo da JVM de `384m` e limite de memória do contêiner do back-end de `768m` |
| Registry | Registries inseguros desabilitados e destino explícito por `-Djib.to.image` para a tarefa `jib`. A publicação exige autorização explícita. |

[Build Gradle](../../backend/build.gradle.kts) · [Docker Compose](../../backend/infra/compose.yaml)

## Evidências e limitações

Os trechos do Gradle e do Compose fornecidos no handoff mostram a correspondência entre a tag gerada por padrão e a tag usada pelo Compose, os controles do contêiner e a configuração da consulta de prontidão.

A política de execução da sessão do piloto bloqueou a leitura direta do workspace. O repositório local estava sem commits, conforme o handoff. As verificações de construção, digest e prontidão feitas posteriormente constam no SEC-001. A publicação em registry, a execução na AWS e o OCR ficaram fora do piloto.

## SEC-001 — Troca da imagem-base

Em 2026-12-12, o build adotou a imagem oficial `eclipse-temurin:25-jre-ubi10-minimal@sha256:eb54ab9fe732eadbd68a10252d959cdc5be7bf568e3cb54f89fd8d9fedcf131c`. O tag Noble ainda apontava para o digest que continha os três achados HIGH da CVE-2026-136270. A variante UBI mantém o mesmo fornecedor de Java e disponibiliza `/bin/bash` para o health check existente. O digest foi conferido no Docker Hub e usado no pull. Na base Linux amd64, `java -version` apresentou Temurin `25.0.5.1+2` LTS e `rpm -q glibc` registrou `glibc-2.39-147.el10_3.2.x86_64`. [Docker Official Images](https://github.com/docker-library/official-images/blob/master/library/eclipse-temurin) · [Aviso do Ubuntu](https://ubuntu.com/security/CVE-2026-136270)

A troca muda a distribuição Linux da imagem e preserva o Jib, a execução como `10001:10001` e o grafo de dependências Java. Os gates continuam exigindo saída zero do Trivy para achados HIGH ou CRITICAL. O Context7 encontrou documentação de extensões em vez do plugin Gradle solicitado. A referência de configuração consultada foi a documentação oficial da versão em uso. [Jib Gradle 3.5.5](https://github.com/GoogleContainerTools/jib/blob/v3.5.5-gradle/jib-gradle-plugin/README.md)

| Verificação local | Resultado |
| --- | --- |
| `gradlew.bat --offline --no-daemon cyclonedxDirectBom` | Sucesso. O SBOM existente estava atualizado. |
| `gradlew.bat --no-daemon jibBuildTar` | Sucesso. Novo TAR em `build/jib-image.tar`. |
| Trivy 0.77.0 com o digest e o filtro HIGH/CRITICAL da CI | Código 0 nos scans da base oficial, do SBOM de runtime e do TAR. Zero achados nas duas severidades. O scan do TAR verificou pacotes do Red Hat 10.3 e dependências Java. |
| Smoke do TAR no Docker Compose | Código 0. Traefik, back-end e PostgreSQL ficaram saudáveis. A rota de readiness retornou `UP` e o usuário da imagem foi confirmado como `10001:10001`. |

A execução hospedada do commit `63e04f2` terminou com aprovação do scan de dependências e do scan da imagem Jib. [GitHub Actions](https://github.com/EudesGomes017/docflow-ai/actions/runs/49050377803)

Os scans locais refletem a base de vulnerabilidades usada na medição. Os testes Java e os gates hospedados têm evidência própria na execução vinculada acima.
