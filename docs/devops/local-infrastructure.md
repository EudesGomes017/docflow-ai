# Infraestrutura local · Docker, Compose e Jib

Docker executa imagens em processos isolados. O Compose conecta serviços e administra a configuração local. Jib monta a imagem Java com camadas para recursos, classes, dependências e base, sem Dockerfile. Use Compose para executar serviços locais juntos e `bootRun` quando quiser executar a JVM no host. Siga os [comandos do back-end](../../backend/README.md) para cada fluxo.

```mermaid
flowchart LR
    W["Windows · cliente ou JVM local"] -->|"loopback"| DB["postgres · app_db"]
    W -->|"loopback"| API["backend · perfil opcional"]
    API -->|"DNS postgres:5432"| DB
    DB --> V["Volume postgres-data"]
    J["Jib · imagem local"] --> API
```

## Como ler o Compose

Para desenvolvimento via HTTP em loopback, o [perfil opcional com Traefik](../implementation/traefik.md) reutiliza a rede e o volume deste guia, com uma origem Web local e o back-end acessível ao proxy pelo DNS do Compose.

| Bloco em [compose.yaml](../../backend/infra/compose.yaml) | Efeito e cuidado |
| --- | --- |
| `postgres.image` e `command` | `pgvector/pgvector:0.8.2-pg17-bookworm`. Banco em UTC, buffers de 128 MiB, `work_mem` de 4 MiB, manutenção de 64 MiB e até 25 conexões. Contêiner limitado a 512 MiB e `shm_size` de 128 MiB. |
| `postgres.volumes` e healthcheck | Persistência em `postgres-data`, bootstrap montado somente para leitura, sonda TCP com `pg_isready` a cada 5 s, timeout de 3 s, 12 tentativas e início de 15 s. |
| `backend.profiles`, `image`, `pull_policy`, `depends_on` | O contêiner é opcional, usa uma imagem existente no Docker local e aguarda o banco saudável. Se a versão/tag mudar, ajuste o valor usado pelo Compose. |
| `backend.environment` e healthcheck | Spring `local`, bind interno em `0.0.0.0`, JDBC pelo serviço `postgres`. Bash consulta readiness por HTTP procurando status 200, a cada 10 s, com timeout de 5 s, 6 tentativas e início de 60 s. |
| Isolamento do back-end | 768 MiB para o contêiner, heap Jib de 384 MiB, UID/GID `10001:10001`, raiz somente leitura, `tmpfs` de 64 MiB com `noexec,nosuid,nodev`, capabilities removidas e elevação desabilitada. |
| `ports`, `networks` e `volumes` | Portas publicadas em loopback. Rede bridge do projeto `<projeto>_docflow-network`. O nome do projeto também delimita o volume. Mudar o projeto pode apontar para outro volume. |

## Variáveis e ciclo de vida

[.env.example](../../backend/infra/.env.example) lista `DOCFLOW_DB_PORT` (5432), `DOCFLOW_BACKEND_PORT` (8080), `DOCFLOW_BACKEND_TAG` (0.1.0-SNAPSHOT) e os três campos de senhas. `DOCFLOW_DB_ADMIN_PASSWORD` inicializa o administrador local. `DOCFLOW_DB_MIGRATION_PASSWORD` e `DOCFLOW_DB_RUNTIME_PASSWORD` são usados pelo bootstrap e fornecidos à aplicação separadamente para Liquibase e Hikari. Mantenha o arquivo real fora do Git. As variáveis de ambiente dos contêineres podem ser inspecionadas por quem tem acesso ao daemon.

A partir de `backend/`, forneça `-f infra/compose.yaml --env-file infra/.env` aos comandos Compose, conforme o [guia de operação](../../backend/README.md). Use `config --quiet` para conferir o modelo, `ps` para a saúde e `docker network inspect` para o vínculo dos serviços. Use `stop` para preservar o ambiente. `down` remove os contêineres e a rede do projeto. Remover volumes destrói dados e exige autorização explícita. A segmentação de redes adicionais e a implantação AWS permanecem planejadas.

[Redes no Compose](https://docs.docker.com/compose/how-tos/networking/) · [Volumes](https://docs.docker.com/engine/storage/volumes/) · [OWASP Docker Security](https://cheatsheetseries.owasp.org/cheatsheets/Docker_Security_Cheat_Sheet.html)
