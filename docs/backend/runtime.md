# Back-end · build, arquitetura e execução

## Do código ao processo

O Java 25 é a toolchain declarada no [build](../../backend/build.gradle.kts). O Spring Boot 4.2.1 reúne a autoconfiguração e o servidor HTTP. O Gradle Kotlin DSL descreve plugins, dependências e tarefas. Use o Wrapper do projeto para reproduzir a distribuição Gradle 9.9.3 e a validação SHA-256 configuradas em [gradle-wrapper.properties](../../backend/gradle/wrapper/gradle-wrapper.properties). O JDK compila e testa. A imagem de execução usa JRE.

| Bloco | Função e quando usar |
| --- | --- |
| `plugins` | `java` define compilação e testes. Spring Boot cria `bootRun` e `bootJar`. Jib 3.5.5 empacota em imagem. JaCoCo mede testes. CycloneDX 3.6.1 inventaria o classpath de execução. |
| `group`, `version`, `java.toolchain` | Identidade `br.com.docflow:docflow-backend:0.1.0-SNAPSHOT` e Java 25. O nome vem de `settings.gradle.kts`. A versão também alimenta a tag Jib padrão. |
| `repositories` e `dependencies` | O Maven Central fornece artefatos ao Gradle. Os BOMs do Boot e Modulith 2.2.0 coordenam versões. Web MVC, Actuator, Security, JPA, JDBC, Liquibase, Validation e API Modulith compõem a aplicação. O driver PostgreSQL fica em `runtimeOnly`. A presença de JPA e Validation no build não implica entidades ou validação de DTOs de negócio. |
| Dependências de teste | Boot Test, Spring Test, JUnit Jupiter, AssertJ, Modulith Core, ArchUnit 1.5.1 e Testcontainers PostgreSQL/JUnit. O Platform Launcher fica no runtime de teste. |
| `tasks.test`, `jacoco` e `check` | JUnit Platform, heap de 384 MiB, relatório HTML/XML e gate de cobertura de linhas de 81%. |
| `cyclonedxDirectBom` | Inventaria `runtimeClasspath`, útil para auditoria e SCA, sem representar toda a imagem do sistema operacional. |
| [gradle.properties](../../backend/gradle.properties) | Limita o daemon a 768 MiB, fixa UTF-8 e reduz workers a dois no notebook. São limites distintos do heap de testes e da JVM no contêiner. |

O Wrapper é a entrada cotidiana. `bootRun` serve à execução local com JDK e UTC. `bootJar` cria o executável. `jibDockerBuild` carrega uma imagem no Docker local e `jibBuildTar` exporta o TAR para análise ou transferência autorizada. A tarefa `jib` é destinada a publicação autorizada e exige o destino explícito. Veja [DOC-001](../implementation/google-jib.md) e os [comandos operacionais](../../backend/README.md).

### Atualização de segurança dos BOMs

O build passou a usar Spring Boot 4.2.0 e Spring Modulith 2.2.0 em conjunto após o Trivy apontar 43 ocorrências no SBOM de execução da base 4.0.2, sendo 32 HIGH e 11 CRITICAL. A atualização usa os BOMs para coordenar as dependências transitivas e mantém o bloqueio do Trivy para essas severidades. O PR #2 do Dependabot aprovou os scans de SBOM e de imagem no próprio commit. [Execução com bloqueio](https://github.com/EudesGomes017/docflow-ai/actions/runs/49042282925) · [Execução do Dependabot](https://github.com/EudesGomes017/docflow-ai/actions/runs/48117954553)

Na atualização do Spring, o `check` passou em Linux com Java 25, Testcontainers e a verificação de cobertura. O Gradle gerou o JAR, o SBOM e o TAR do Jib no Windows. O Trivy encontrou zero ocorrências HIGH ou CRITICAL nas dependências Java. Naquela execução, o TAR retornou código 1 por três ocorrências HIGH da CVE-2026-136270 em `libc-bin`, `libc6` e `locales` da imagem Temurin Noble. O digest continha a versão `2.39-0ubuntu8.12`. O Ubuntu publicou a correção em `2.39-0ubuntu8.13`. [Aviso do Ubuntu](https://ubuntu.com/security/CVE-2026-136270)

O SEC-001 substituiu essa base pelo Temurin 25 JRE oficial em UBI 10 Minimal. Os novos scans do SBOM e do TAR passaram localmente com zero ocorrências HIGH ou CRITICAL. O [registro do Jib](../implementation/google-jib.md#sec-001--troca-da-imagem-base) detalha o digest, a decisão e as verificações.

O Context7 retornou a documentação corrente sem indexar a versão exata 4.2.0. A referência oficial do plugin Gradle e as releases do Boot e do Modulith fundamentam a atualização. [Spring Boot 4.2.0](https://github.com/spring-projects/spring-boot/releases/tag/v4.2.0) · [Spring Modulith 2.2.0](https://github.com/spring-projects/spring-modulith/releases/tag/2.2.0) · [Gerenciamento de dependências no Gradle](https://docs.spring.io/spring-boot/4.2/gradle-plugin/managing-dependencies.html)

## Análise estática Java

O [Checkstyle](../../backend/config/checkstyle/checkstyle.xml) aplica convenções de nomes, separação e espaços entre elementos. Ele aponta imports ociosos e imports com curinga. O [PMD](../../backend/config/pmd/ruleset.xml) procura capturas vazias de exceção, verificações de nulidade defeituosas, métodos privados ociosos, condicionais muito aninhadas e concatenação em loops. O SpotBugs complementa essas verificações analisando bytecode com confiança alta. O CPD coleta evidências de duplicação em Java de produção para orientar revisão.

### Design Patterns e decisões de engenharia

As ferramentas integram o ciclo de verificação do Gradle e compartilham a configuração entre `main` e `test`, com CPD restrito a `main`. A escolha permite reproduzir os gates com um único `check` local e no job existente, aproveitando a mesma compilação. A análise de padrões GoF é inaplicável à configuração de build. Cada ferramenta usa heap máximo de 256 MiB e o PMD usa uma thread. O limite do Gradle permanece em dois workers. As dependências das ferramentas ficam no build e o SBOM continua inventariando `runtimeClasspath`.

O Context7 retornou a documentação corrente do Gradle sem confirmar correspondência com 9.9.3. As versões publicadas e a execução com o Wrapper do projeto sustentam a configuração. Consulte [escopo, comandos e evidências](../devops/ci-cd.md#quality-001--análise-estática-java).

## Organização e arquivos Java

```mermaid
flowchart LR
    A["DocFlowApplication.main"] --> B["Spring Boot · MVC e Actuator"]
    B --> C["operations · HttpSecurityConfiguration"]
    C --> D["GET de saúde permitido"]
    C --> E["Demais rotas negadas"]
    B --> F["Persistência quando o perfil estiver ativo"]
```

- [DocFlowApplication.java](../../backend/src/main/java/br/com/docflow/DocFlowApplication.java) contém `main`, inicia o Spring e exclui a configuração automática do usuário padrão de segurança.
- [operations/package-info.java](../../backend/src/main/java/br/com/docflow/operations/package-info.java) declara o módulo Spring Modulith sem dependências permitidas de outros módulos.
- [HttpSecurityConfiguration.java](../../backend/src/main/java/br/com/docflow/operations/infrastructure/web/HttpSecurityConfiguration.java) produz a `SecurityFilterChain` em `securityFilterChain`. Desabilita request cache e logout, permite somente os três GETs de saúde e nega o restante.

A arquitetura hexagonal prevista orienta adaptadores → aplicação → domínio. Use `infrastructure` para integrações e `application` para portas e casos de uso quando houver domínio real. O único módulo atual é `operations`. O [teste estrutural](../testing/security-and-tests.md) verifica esse módulo e prepara as regras para futuros pacotes de negócio.

## Configuração por ambiente

| Arquivo | Blocos relevantes e implicação |
| --- | --- |
| [application.yml](../../backend/src/main/resources/application.yml) | Nome `docflow-backend`. Agrupa `persistence` em `local` e `prod`. O documento condicional `!persistence` exclui a autoconfiguração do DataSource. Bind padrão em loopback, shutdown gracioso e omissão de detalhes de erro. Actuator expõe apenas `health`, em leitura, sem descoberta, detalhes nem componentes. Probes estão habilitados. Logging raiz INFO. |
| [application-local.yml](../../backend/src/main/resources/application-local.yml) | Porta 8080 e SQL desabilitado. O Compose substitui apenas o bind interno por `0.0.0.0`, mantendo a publicação em loopback no host. |
| [application-test.yml](../../backend/src/main/resources/application-test.yml) | Porta aleatória, logging WARN e, quando houver persistência, pool de uma conexão com espera de 2 s. |
| [application-prod.yml](../../backend/src/main/resources/application-prod.yml) | Management dedicado em `127.0.0.1:8081`, logs ECS no console e `sslmode: verify-full` na configuração Hikari. Configure TLS também na URL usada pelo Liquibase. |
| [application-persistence.yml](../../backend/src/main/resources/application-persistence.yml) | DataSource, Hikari, Hibernate, Liquibase, silêncio de logs SQL/bind e readiness com o indicador `db`. Veja [persistência](../database/persistence.md). |

Use liveness para avaliar o processo sem depender do banco. Use readiness para encaminhar tráfego apenas quando aplicação e dependências do perfil estiverem disponíveis. Os endpoints são técnicos. Atualmente não há autenticação de negócio, sessão JDBC, OAuth2/OIDC ou rotas de domínio implementadas.

[Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html) · [Spring Boot Actuator](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html) · [Spring Modulith](https://docs.spring.io/spring-modulith/reference/fundamentals.html) · [Google Jib](https://github.com/GoogleContainerTools/jib)
