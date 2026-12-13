# DocFlow AI · Back-end

Fundação do monólito modular em Java 25, Spring Boot 4.2.0 e Spring Modulith 2.2.0. O build usa Gradle 9.9.3 com Kotlin DSL e valida a distribuição do Wrapper por SHA-256.

Os workflows, os checks de segurança e os comandos do JaCoCo e SBOM estão no [guia de CI/CD](../docs/devops/ci-cd.md).

## PostgreSQL no Windows

Use o PowerShell na pasta `backend`, com Docker Desktop em modo Linux. Copie `infra/.env.example` para `infra/.env` na primeira configuração e preencha as três senhas com valores locais distintos, como UUIDs gerados com `[guid]::NewGuid()`, sem aspas no arquivo. O arquivo `.env` fica fora do versionamento.

```powershell
Copy-Item infra/.env.example infra/.env
notepad infra/.env
docker compose -f infra/compose.yaml --env-file infra/.env config --quiet
docker compose -f infra/compose.yaml --env-file infra/.env up -d --wait
docker compose -f infra/compose.yaml --env-file infra/.env ps
```

O PostgreSQL 17 com pgvector 0.8.2 escuta em `127.0.0.1:5432` por padrão. Ajuste `DOCFLOW_DB_PORT` se a porta já estiver ocupada. O contêiner usa até 512 MiB e configura `shared_buffers=128MB`, `work_mem=4MB` e até 25 conexões. O bootstrap é executado na primeira inicialização do volume. Alterar o `.env` depois dessa etapa não altera senhas já provisionadas no banco.

## Compilar, testar e executar

Confirme que `java -version` aponta para um JDK 25. Se necessário, ajuste `JAVA_HOME` para a raiz do JDK. Os testes com Testcontainers usam um PostgreSQL descartável e exigem Docker disponível. O PostgreSQL do Compose pode permanecer parado durante os testes.

```powershell
.\gradlew.bat clean test
.\gradlew.bat check
.\gradlew.bat bootJar
```

Na sessão que executará o back-end, carregue apenas as credenciais da aplicação e da migração. Use o mesmo valor de porta definido em `infra/.env`.

```powershell
Get-Content infra/.env | ForEach-Object {
    if ($_ -match '^(DOCFLOW_DB_(MIGRATION|RUNTIME)_PASSWORD)=(.*)$') {
        Set-Item "Env:$($Matches[1])" $Matches[3]
    }
}
$env:DOCFLOW_DB_URL = 'jdbc:postgresql://127.0.0.1:5432/app_db?connectTimeout=5&socketTimeout=15'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

O Liquibase executa as migrations durante a inicialização, antes da validação do Hibernate e da liberação do readiness. Em outro terminal, confirme os changesets registrados no banco.

```powershell
docker compose -f infra/compose.yaml --env-file infra/.env exec postgres psql -U docflow_admin -d app_db -c 'SELECT id, orderexecuted FROM docflow_meta.databasechangelog ORDER BY orderexecuted'
```

Em outro terminal, consulte os checks de disponibilidade. Os checks individuais retornam `{"status":"UP"}`. O endpoint agregado também lista os nomes dos grupos `liveness` e `readiness`.

```powershell
Invoke-RestMethod http://127.0.0.1:8080/actuator/health
Invoke-RestMethod http://127.0.0.1:8080/actuator/health/liveness
Invoke-RestMethod http://127.0.0.1:8080/actuator/health/readiness
```

Para executar o artefato empacotado, encerre o `bootRun` com Ctrl+C e execute o comando abaixo.

```powershell
java '-Duser.timezone=UTC' -jar build/libs/docflow-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```

Após encerrar o back-end, pare o PostgreSQL e preserve o volume.

```powershell
docker compose -f infra/compose.yaml --env-file infra/.env stop
```

## Imagem do back-end com Google Jib

O Jib 3.5.5 monta a imagem a partir das classes compiladas, recursos e dependências. O modo `exploded` separa esses componentes em camadas e permite reutilizar a base e as dependências do cache entre builds. A tag padrão acompanha a versão do projeto em `build.gradle.kts`.

| Tarefa | Resultado |
| --- | --- |
| `bootRun` | Executa o Spring Boot no Windows com o código compilado pelo Gradle. |
| `bootJar` | Gera o JAR executável em `build/libs/`. |
| `jibDockerBuild` | Monta e carrega a imagem no Docker local. |
| `jibBuildTar` | Exporta para `build/jib-image.tar`, que pode ser importado com `docker load`. |
| `jib` | Envia a imagem ao registry informado explicitamente por `-Djib.to.image`. |

```powershell
.\gradlew.bat jibDockerBuild
docker images docflow-backend
docker image inspect docflow-backend:0.1.0-SNAPSHOT
.\gradlew.bat jibBuildTar
docker load --input build/jib-image.tar
```

Para rodar o back-end opcional no Compose, use o perfil Compose `backend`. A imagem precisa estar no Docker local. Se mudar a versão Gradle, ajuste `DOCFLOW_BACKEND_TAG` no `infra/.env`. O Spring usa o perfil `local` e conecta ao serviço `postgres:5432` na rede do Compose. A porta publicada do back-end é `127.0.0.1:8080` por padrão. Ajuste `DOCFLOW_BACKEND_PORT` se estiver usando essa porta no Windows.

```powershell
docker compose -f infra/compose.yaml --env-file infra/.env --profile backend up -d --wait
docker compose -f infra/compose.yaml --env-file infra/.env --profile backend ps
Invoke-RestMethod http://127.0.0.1:8080/actuator/health/readiness
docker compose -f infra/compose.yaml --env-file infra/.env --profile backend stop
```

O serviço usa Eclipse Temurin 25 JRE sobre Red Hat UBI 10 Minimal, fixado por digest, com UID/GID `10001:10001`, JVM em UTC e heap máximo de 384 MiB. O Compose limita o contêiner a 768 MiB, remove capabilities, impede elevação de privilégios e monta o sistema de arquivos somente leitura, com `/tmp` em memória. O healthcheck usa um GET de readiness e aguarda o PostgreSQL saudável antes de iniciar o back-end.

As senhas locais são injetadas na execução pelo Compose. Proteja o `infra/.env` e o acesso ao daemon Docker, pois operadores do daemon podem inspecionar variáveis do contêiner. Em um ambiente gerenciado, injete segredos pelo serviço de execução. A base fixada torna a origem reproduzível. Revise periodicamente o digest e faça análise de vulnerabilidades da base e da imagem final antes de publicar. [OWASP Docker Security](https://cheatsheetseries.owasp.org/cheatsheets/Docker_Security_Cheat_Sheet.html)

### Publicação futura no Amazon ECR

Em um ambiente autorizado, use um repositório ECR provisionado, autenticação temporária via credential helper ECR ou `aws ecr get-login-password` com `docker login --password-stdin`, e uma identidade IAM limitada ao repositório de destino. Quando o destino exigir OCI, configure o formato na tarefa de publicação. Exemplo para uso futuro, após autenticação e autorização. [Autenticação no Amazon ECR](https://docs.aws.amazon.com/AmazonECR/latest/userguide/registry_auth.html)

```powershell
.\gradlew.bat '-Djib.to.image=ACCOUNT_ID.dkr.ecr.REGION.amazonaws.com/docflow-backend:0.1.0-SNAPSHOT' '-Djib.container.format=OCI' jib
```

### Dependências nativas de OCR

A imagem inicial atende ao runtime Java. Se o OCR precisar de Tesseract e pacotes de idioma, use uma base própria versionada e examinada quando o OCR rodar no mesmo processo de implantação. Considere um worker separado quando for necessário isolar o parser, limitar recursos ou ajustar a concorrência do OCR independentemente da API.

## Rede Docker

O Compose cria e gerencia a rede bridge `docflow-network` automaticamente. O nome no Docker recebe o prefixo do projeto, como `infra_docflow-network` na execução padrão. Se executar pilhas em paralelo, use um nome de projeto distinto com `-p` e ajuste as portas publicadas. Para continuar usando o volume de uma pilha existente, mantenha o mesmo nome de projeto.

```mermaid
flowchart LR
    Host["Windows · navegador e bootRun"]
    subgraph Net["Rede bridge · projeto_docflow-network"]
        Backend["backend · perfil opcional"]
        Postgres["postgres · PostgreSQL e pgvector"]
        Backend -->|"JDBC via DNS · postgres:5432"| Postgres
    end
    Host -->|"HTTP · 127.0.0.1:8080"| Backend
    Host -->|"JDBC do bootRun · 127.0.0.1:5432"| Postgres
```

Dentro da rede, use nomes de serviço e portas internas. No Windows, use `127.0.0.1` e as portas publicadas, que podem ser ajustadas em `infra/.env`. Dentro de um contêiner, `127.0.0.1` aponta para o próprio contêiner. A rede compartilhada permite comunicação entre seus membros, então mantenha a autenticação dos serviços e publique somente as portas necessárias em loopback. [Redes no Docker Compose](https://docs.docker.com/compose/how-tos/networking/)

```powershell
docker network ls --filter label=com.docker.compose.network=docflow-network
docker network inspect infra_docflow-network
```

Use no segundo comando o nome efetivo retornado na listagem. O Compose remove a rede gerenciada ao desmontar a pilha com `down`. Para apenas parar os contêineres, use `stop`.

### Segmentação futura

| Segmento | Comunicação prevista |
| --- | --- |
| Web | Ponto de entrada, Angular e API. |
| Dados | Back-end, PostgreSQL e MinIO, com acesso apenas de consumidores autorizados. |
| Autenticação | Back-end e ZITADEL, com acesso ao banco de identidade e fluxos OIDC do navegador conforme a implantação. |
| IA | Adaptadores e workers que precisam acessar o Ollama. |
| Observabilidade | Prometheus, Grafana e endpoints de métricas autorizados. |

Adicione os segmentos conforme os serviços forem implementados. Conecte os serviços apenas às redes que precisarem alcançar. Reserve `internal: true` para segmentos que possam operar sem conectividade externa e preserve o acesso externo necessário aos fluxos OIDC e a outras integrações.

## Perfis e exposição HTTP

Para acessar o back-end em `http://app.localhost:8081`, use o profile opcional `proxy` com os dois arquivos Compose. O [guia do Traefik](../docs/implementation/traefik.md) descreve a execução em loopback e os comandos de verificação.

| Perfil | Comportamento |
| --- | --- |
| `local` | Persiste no PostgreSQL configurado, expõe HTTP na porta 8080 em loopback e usa pool Hikari de até cinco conexões. |
| `test` | Porta aleatória em loopback. A suíte de persistência ativa também o perfil `persistence` e usa pool de uma conexão. |
| `prod` | Exige PostgreSQL, registra logs JSON em stdout e publica o Actuator na porta 8081 em loopback. Use uma URL JDBC com `sslmode=verify-full`, CA confiável e timeouts para ambas as conexões, runtime e Liquibase. |

O Spring Security permite apenas os três GETs de saúde na interface em que o Actuator está publicado. O Actuator omite componentes e detalhes. O liveness acompanha o ciclo de vida do processo. O readiness inclui o indicador JDBC quando a persistência estiver ativa. Sem perfil ativo, a aplicação conserva o modo de fundação sem banco. Com `local` ou `prod`, falhas de conexão ou migração impedem a inicialização.

## Banco, migrações e privilégios

- `docflow_admin` provisiona `app_db`, papéis, schemas administrativos e pgvector no Compose. Em RDS, o operador habilita a extensão `vector` no schema `extensions` e aplica o mesmo modelo de privilégios com a conta administrativa disponível naquele ambiente.
- `docflow_migrator` é dono do banco da aplicação e do schema `docflow_meta`. O Liquibase usa essa credencial para criar o schema `app` e registrar os changesets. O changeset de pgvector exige `extensions` e registra a instalação idempotente. A pré-instalação administrativa mantém o migrador sem superusuário.
- `docflow_runtime` tem `CONNECT` e `USAGE` nos schemas necessários, sem DDL, superusuário, BYPASSRLS ou acesso ao histórico do Liquibase. As próximas migrations devem conceder privilégios explícitos por objeto. Hibernate usa `ddl-auto=validate`.
- O rollback do schema inicial usa `RESTRICT`. A remoção de pgvector exige um procedimento administrativo porque a extensão pode ter objetos dependentes.
- O PostgreSQL e os papéis têm UTC como padrão. O Hikari aplica UTC em cada conexão física, pois o driver pode enviar o fuso da JVM na conexão. O `bootRun` e o comando do JAR acima usam JVM em UTC também para a conexão de migração. Um futuro banco do ZITADEL terá nome, proprietário e credenciais próprios, com `CONNECT` revogado de `PUBLIC`.

## Convenções multi-tenant

Use UUIDs e `tenant_id NOT NULL` nas tabelas por organização. Inclua `tenant_id` nas chaves únicas, chaves estrangeiras compostas e índices conforme os relacionamentos e padrões de consulta. Ative `ENABLE` e `FORCE ROW LEVEL SECURITY` e defina `USING` e `WITH CHECK` na migration de cada domínio. A aplicação continua responsável pelos filtros de tenant e ACL.

Vincule o UUID previamente autorizado pelo servidor com um parâmetro em `SELECT set_config('app.tenant_id', ?, true)` dentro da mesma transação e conexão das consultas protegidas. Use `nullif(current_setting('app.tenant_id', true), '')::uuid` na política para negar acesso quando o contexto estiver ausente. Use parâmetros nas consultas e limites explícitos de transação. A configuração local à transação deve ser descartada tanto em commit quanto em rollback antes de reutilizar a conexão.

A suíte de integração cria uma tabela apenas no banco descartável do contêiner, fora das migrations distribuídas. Ela verifica RLS e consulta de vetores sintéticos com uma conexão do pool reutilizada entre transações.

## Fronteiras do monólito

`br.com.docflow.operations` contém a política HTTP operacional. Os módulos de negócio serão adicionados sob `br.com.docflow` à medida que ganharem funcionalidades.

- `domain` concentra modelos e regras de negócio em Java.
- `application.usecase` coordena casos de uso. `application.port.in` e `application.port.out` definem as portas de entrada e saída conforme necessário.
- `infrastructure.web`, `infrastructure.persistence` e `infrastructure.integration` implementam os adaptadores.
- Use interfaces públicas explícitas entre módulos, por meio da API do módulo ou de uma interface nomeada do Spring Modulith.

Os testes verificam a descoberta do módulo operacional e as fronteiras via Spring Modulith. As regras ArchUnit se aplicam aos pacotes de domínio e aplicação assim que houver classes nessas camadas. Os testes HTTP iniciam o servidor real usando o perfil `test`. O relatório fica em `build/reports/tests/test/index.html`.

## Decisões documentais

Os oito PDFs de arquitetura foram localizados na pasta acima da raiz do projeto. A pasta `docs/architecture/` e a edição do back-end atualizada para Gradle Kotlin DSL estavam ausentes. O PDF disponível do back-end é a revisão 1.0 de 15/11/2026, cujo § 5 menciona artefatos Maven. Para o build, prevalecem as decisões explícitas do `AGENTS.md` e da tarefa atual. A diretriz de proteger liveness na infraestrutura foi aplicada com acesso por loopback.

Para os futuros módulos, a convenção de pacotes do `AGENTS.md` prevalece sobre o exemplo do § 6 do PDF. Os controladores ficam em `infrastructure.web` e as portas em `application.port`.
