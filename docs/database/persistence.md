# Banco de dados · bootstrap, migrations e escopo de tenant

PostgreSQL 17 e pgvector 0.8.2 são executados pelo Compose local. PostgreSQL guarda dados e aplica privilégios. pgvector disponibiliza tipos e operadores de vetores, já exercitados na fixture da suíte, sem índice ou embeddings de produção. Liquibase versiona a evolução do schema. Hikari reutiliza conexões do aplicativo.

```mermaid
flowchart LR
    A["PostgreSQL · primeira inicialização do volume"] --> B["Bootstrap · papéis, docflow_meta e extensions.vector"]
    B --> C["Liquibase · docflow_migrator"]
    C --> D["app e histórico dos changesets"]
    D --> E["Hibernate validate"]
    F["Hikari · docflow_runtime"] --> E
    F --> G["Actuator · readiness com db"]
```

## Bootstrap e migrations

O [bootstrap](../../backend/infra/postgres/10-docflow-bootstrap.sh) usa o papel administrativo `docflow_admin` e o banco `app_db`. O ponto de montagem em `docker-entrypoint-initdb.d` executa no volume vazio. O script exige as senhas do migrador e do runtime, passa valores ao psql sem interpolar texto SQL cru e usa transação com `ON_ERROR_STOP`. Alterar o arquivo ou as variáveis não reprovisiona automaticamente um volume existente.

| Papel ou schema | Responsabilidade e limite |
| --- | --- |
| `docflow_admin` | Provisionamento local. Não é o usuário JDBC de runtime. |
| `docflow_migrator` | Dono de `app_db` e dos schemas `app` e `docflow_meta`. Executa o Liquibase. |
| `docflow_runtime` | `CONNECT` no banco e `USAGE` em `app` e `extensions`. Sem criação no schema, elevação ao migrador, superusuário, `BYPASSRLS` ou acesso ao histórico Liquibase. |
| `extensions` | Criado no bootstrap para instalar `vector`. Os papéis usam UTC e `search_path` com `pg_catalog, app, extensions`. |
| `public` e `docflow_meta` | O bootstrap revoga privilégios públicos no banco e em `public`. `docflow_meta` guarda o histórico e o lock do Liquibase. |

O [changelog mestre](../../backend/src/main/resources/db/changelog/db.changelog-master.yaml) inclui os changesets em ordem. [001](../../backend/src/main/resources/db/changelog/changes/001-application-schema.yaml) cria `app`, concede uso ao runtime e define rollback com `DROP SCHEMA app RESTRICT`. [002](../../backend/src/main/resources/db/changelog/changes/002-vector-extension.yaml) bloqueia uma extensão instalada em schema divergente e executa `CREATE EXTENSION IF NOT EXISTS`. O bootstrap local já a provisiona administrativamente. Preserve changesets aplicados e evolua por novos arquivos.

## Conexões JDBC

[application-persistence.yml](../../backend/src/main/resources/application-persistence.yml) usa `DOCFLOW_DB_URL` para as duas conexões, com usuários e senhas separados. Hikari usa no máximo `DOCFLOW_DB_POOL_SIZE` (padrão 5), mínimo ocioso 1, espera por conexão de 5 s, validação de 2 s, `initialization-fail-timeout` de 1 ms, UTC no início da conexão e timeouts JDBC de conexão/leitura de 5/10 s nas propriedades do driver. Parâmetros da URL podem definir timeouts específicos. Liquibase usa o driver PostgreSQL e histórico em `docflow_meta`. Hibernate valida o schema em UTC, com `open-in-view: false`, sem gerar DDL.

No Windows, configure a URL para o loopback publicado. Entre contêineres, use `postgres:5432` pelo DNS do Compose. Veja os [comandos de operação](../../backend/README.md). Use migrações para evolução estrutural e preserve o volume ao parar os serviços.

## Isolamento de tenant

O padrão demonstrado em [PostgresPersistenceTests](../../backend/src/test/java/br/com/docflow/PostgresPersistenceTests.java) usa uma transação JDBC e `set_config('app.tenant_id', ?, true)` com o UUID serializado em texto como parâmetro. A fixture `app.rls_fixture` combina RLS forçada, política de leitura/escrita e contexto transacional. Com o pool reduzido a uma conexão, a suíte comprova reutilização sem herdar o contexto após commit ou rollback, leitura por tenant, rejeição de inserção cruzada e distância vetorial com dados sintéticos. O runtime da fixture tem privilégios apenas de `SELECT` e `INSERT`.

Use o padrão em módulos futuros somente após vincular o tenant a uma identidade autenticada e autorização do servidor. A migração atual não cria tabelas de domínio, políticas RLS de produção ou resolução de tenant para requisições. As provas da fixture também não substituem controles por documento. Testcontainers provisiona banco descartável. Evite apontar essa suíte para um banco persistente.

[Row-Level Security](https://www.postgresql.org/docs/17/ddl-rowsecurity.html) · [pgvector](https://github.com/pgvector/pgvector) · [Liquibase](https://docs.liquibase.com/) · [Testcontainers PostgreSQL](https://java.testcontainers.org/modules/databases/postgres/)
