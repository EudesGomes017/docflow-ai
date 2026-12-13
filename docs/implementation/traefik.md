# INFRA-003 — Traefik e HTTP local

Traefik 3.8.2 recebe o tráfego web em `app.localhost` no perfil opcional `proxy`. O INFRA-003-FIX usa HTTP em loopback para desenvolvimento com dados sintéticos. O Spring Security continua responsável pelas decisões de autorização.

## Arquivos e arquitetura

| Arquivo | Responsabilidade |
| --- | --- |
| [compose.yaml](../../backend/infra/compose.yaml) | PostgreSQL, imagem Jib do back-end, rede bridge e volume persistente. Mantém o fluxo com acesso direto para desenvolvimento. |
| [compose.traefik.yaml](../../backend/infra/compose.traefik.yaml) | Adiciona Traefik ao perfil `proxy`, reutiliza a rede e remove a publicação da porta do back-end com `ports: !reset []`. |
| [traefik.yaml](../../backend/infra/traefik/traefik.yaml) | Configuração estática de entrypoints, File Provider, health check e logs. |
| [routes.yaml](../../backend/infra/traefik/dynamic/routes.yaml) | Configuração dinâmica de rotas, middleware, transporte para o back-end. |
| [Verificação do Compose](../../.github/ci/check-compose.py) | Confere o modelo renderizado, incluindo rede, portas, health checks e restrições do proxy. |

```mermaid
flowchart LR
    A["Cliente local"] -->|"HTTP app.localhost:8081 · loopback"| T["Traefik"]
    subgraph N["docflow-network"]
        T -->|"HTTP backend:8080 · /api e readiness"| B["Spring Boot"]
        B -->|"JDBC postgres:5432"| P["PostgreSQL"]
    end
    P --- D[("postgres-data")]
```

## Design Patterns e decisões de engenharia

**Reverse Proxy.** Padrão de infraestrutura fornecido pelo Traefik. Use-o quando o cliente precisar de uma origem web comum e seleção do destino por domínio e caminho. Para executar ou depurar isoladamente o back-end, `bootRun` e o acesso local direto têm menor custo operacional. Neste fluxo, o proxy recebe a conexão, seleciona a rota e encaminha a requisição por DNS interno para `backend:8080`. A aplicação autoriza ou nega a operação. A conexão JDBC segue diretamente para `postgres:5432`. O roteamento centralizado acrescenta um serviço. O HTTP simplifica a execução local e limita o perfil a testes com dados sintéticos.

**Load Balancer.** O serviço `loadBalancer` define o conjunto de destinos e o transporte. Hoje contém uma única instância, portanto cada rota aceita segue ao mesmo back-end. Distribuição de carga é útil com réplicas saudáveis e requer estratégia de sessão, health checks e capacidade. Para um único back-end local, basta cadastrar um destino. O `depends_on` espera o readiness inicial do back-end, e o `ping` interno verifica a saúde do Traefik separadamente.

**HTTPS em produção (planejado).** Defina listeners e entrypoints separados do perfil local, termine TLS na borda, gerencie renovação de certificados e avalie TLS entre serviços conforme o ambiente. Na AWS, a opção é um listener HTTPS do ALB com certificado do ACM. A revisão da decisão está no [ADR 0002](../adr/0002-traefik-local-ingress.md).

## Rotas e segurança

- `http://app.localhost:8081` responde diretamente em HTTP, sem redirecionamento. A rota `/api` e seus subcaminhos mantêm o prefixo. A fundação atual retorna `403` nessas chamadas por política do Spring Security.
- `GET /actuator/health/readiness` é o único endpoint Actuator roteado. Caminhos administrativos e a liveness do Spring permanecem fora das rotas públicas. O `ping` do Traefik escuta no loopback do próprio contêiner em `8082`.
- O proxy reconstrói os cabeçalhos de encaminhamento a partir da conexão recebida e descarta os valores padrão enviados por clientes sem confiança configurada. O middleware remove `Forwarded`, `X-Forwarded-Prefix`, `X-Forwarded-Scheme` e `X-Scheme`. No perfil proxy, Spring Boot 4.2.0 usa `server.request.header.forwarded.strategy=none`. Revise a política e a delimitação do salto confiável antes de consumir os cabeçalhos para redirects de autenticação.
- Traefik usa UID/GID `10002:10002`, filesystem somente leitura, zero capabilities, `no-new-privileges`, limite de 128 MiB e 64 processos. A configuração usa apenas o File Provider. Dashboard, API administrativa e Docker Socket ficam fora da superfície do serviço.
- O access log JSON permite apenas horário, duração, rota e códigos HTTP e tem rotação de dois arquivos de 5 MB. Cabeçalhos, query, identidade e caminho ficam fora do access log. `X-Content-Type-Options: nosniff` é aplicado; CORS permissivo e HSTS de desenvolvimento ficam desativados. Há limites de 60 s de leitura, 90 s de conexão ociosa, 5 s para conectar ao destino e 30 s para os cabeçalhos de resposta. Revise-os quando houver streaming, uploads ou gRPC. [OWASP HTTP Headers](https://cheatsheetseries.owasp.org/cheatsheets/HTTP_Headers_Cheat_Sheet.html)

## Operação no Windows

Use uma versão do Docker Compose com suporte a `!reset` e valide com `config --quiet`. A versão v5.8.1 foi a usada na execução via WSL. Execute a partir de `backend`, com `infra/.env` configurado conforme o [guia de operação](../../backend/README.md). Se usar `-p` ou `COMPOSE_PROJECT_NAME` no fluxo existente, preserve o mesmo nome para reutilizar a rede e o volume. [Merge no Docker Compose](https://docs.docker.com/reference/compose-file/merge/#reset-value)

Use `http://app.localhost:8081` no navegador. No curl, `--resolve` permite fixar o IP de loopback se o cliente não resolver o nome. O perfil funciona sem editar o arquivo hosts ou configurar certificados. Reserve `auth.localhost` para o ZITADEL futuro, sem rota ativa.

**Inicialização e diagnóstico.** Verifique se a porta local `8081` está livre.

```powershell
.\gradlew.bat jibDockerBuild
docker compose -f infra/compose.yaml -f infra/compose.traefik.yaml --env-file infra/.env --profile proxy config --quiet
docker compose -f infra/compose.yaml -f infra/compose.traefik.yaml --env-file infra/.env --profile proxy up -d --wait
docker compose -f infra/compose.yaml -f infra/compose.traefik.yaml --env-file infra/.env --profile proxy ps
docker compose -f infra/compose.yaml -f infra/compose.traefik.yaml --env-file infra/.env --profile proxy logs --tail 50 traefik backend
curl.exe --noproxy app.localhost --resolve app.localhost:8081:127.0.0.1 http://app.localhost:8081/actuator/health/readiness
curl.exe --noproxy app.localhost --resolve app.localhost:8081:127.0.0.1 -i http://app.localhost:8081/api
```

Para voltar ao modo direto, pare e remova apenas o contêiner Traefik com os dois arquivos Compose e o perfil `proxy`, depois execute o Compose base com perfil `backend` para reaplicar o mapeamento local do back-end. Para `bootRun`, siga a [operação local existente](../../backend/README.md). Preserve o volume em todas as operações.

## Evolução planejada

- Angular poderá receber as rotas Web de `app.localhost`; o back-end continuará recebendo `/api`. Defina os caminhos OAuth2, callback, login e logout com os contratos reais de aplicação e provedor. Preserve o prefixo e teste cookies seguros, CSRF, redirects e autorização.
- ZITADEL terá o domínio reservado `auth.localhost`. Valide URL externa, issuer e hosts autorizados conforme a versão adotada. Se o proxy terminar TLS, o tráfego gRPC ao ZITADEL exige HTTP/2 sem TLS no trecho interno (h2c), com configuração e testes específicos. [ZITADEL Reverse Proxy](https://zitadel.com/docs/self-hosting/manage/reverseproxy/reverse_proxy)
- Na AWS, Route 53 poderá resolver o domínio público, ACM provisionar certificados públicos apropriados e ALB aplicar listeners, regras de host/path e redirecionamento. Target Groups cuidam de destino, protocolo e saúde das tarefas ECS. A migração exige verificar HTTP/2/gRPC, health checks, restrição por security group e política de cabeçalhos no novo perímetro. [Listeners ALB](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-listeners.html) · [Target Groups](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-target-groups.html)

## Evidências e limitações

O smoke do INFRA-003-FIX passou com código 0 em projeto Compose isolado. Traefik, Jib/Spring Boot 4.2.0 e PostgreSQL com pgvector ficaram saudáveis. O readiness retornou `200` mesmo com cabeçalhos de encaminhamento forjados. `/api` e `/api/smoke` retornaram `403` do Spring Security. Nenhuma dessas respostas teve redirecionamento. `/api-other`, `/actuator/env`, liveness e o host `auth.localhost` retornaram `404` do proxy.

A inspeção confirmou apenas `127.0.0.1:8081` publicado pelo proxy, portas do back-end restritas à rede Docker e PostgreSQL acessível pelo loopback. O Traefik montou somente os dois caminhos de configuração. Os volumes dos projetos de teste anterior e atual permaneceram disponíveis. `bash .github/ci/validate.sh` passou. O teste usou dados sintéticos e dispensou certificados e mkcert.

Na validação anterior do INFRA-003, o Trivy retornou zero achados HIGH ou CRITICAL na imagem fixada do Traefik e avisou que a versão do Alpine não estava na lista EOL do scanner. O [SEC-001](google-jib.md#sec-001--troca-da-imagem-base) registra a troca da base do back-end, os scans locais aprovados e o smoke com Traefik e PostgreSQL.

Gitleaks passou no diretório de infraestrutura e Semgrep passou com a configuração da CI. A inspeção dos YAML confirmou que o perfil local tem apenas o entrypoint HTTP publicado, sem redirecionamento ou montagem TLS.

O Context7 retornou documentação corrente para a consulta do Traefik, sem índice exato da versão 3.8.2. A tag da release, o digest retornado pelo registry, a documentação oficial e os metadados do Spring Boot 4.2.0 sustentaram a configuração. [Traefik 3.8.2](https://github.com/traefik/traefik/releases/tag/v3.8.2) · [Entrypoints](https://doc.traefik.io/traefik/reference/install-configuration/entrypoints/) · [Health check](https://doc.traefik.io/traefik/reference/install-configuration/observability/healthcheck/)
