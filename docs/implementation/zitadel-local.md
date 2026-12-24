# AUTH-001 — ZITADEL local

O perfil opcional `identity` disponibiliza ZITADEL e Login V2 v4.22.1 em `http://auth.localhost:8081`. O Spring Boot e o aplicativo continuam em `app.localhost:8081`. A integração do cliente OAuth2 e de sessões do aplicativo é uma etapa futura.

## Design Patterns e decisões de engenharia

O [Reverse Proxy existente](traefik.md#design-patterns-e-decisões-de-engenharia) seleciona a identidade pelo host e envia o caminho `/ui/v2/login` ao Login V2. Os demais caminhos do host seguem para a API por HTTP/2 sem TLS (h2c). O acesso externo usa HTTP em loopback, com credenciais e dados sintéticos para desenvolvimento. A API recebe o host, a porta e o esquema externos consistentes com o issuer. Para uma implantação remota, planeje HTTPS no listener do AWS ALB com ACM, valide HTTP/2 e gRPC nos target groups e revise o issuer, os cookies e as origens autorizadas.

A mesma instância PostgreSQL hospeda `app_db` e `zitadel_db`. O provisionador pontual usa a credencial administrativa para criar, quando necessário, o banco e o papel exclusivo `docflow_zitadel`. O papel é proprietário apenas do banco de identidade, sem superusuário ou privilégios de criação de bancos e papéis. A API inicializa o schema e executa a aplicação com esse papel. Essa divisão mantém um único servidor no notebook e separa os acessos por banco. O servidor e os recursos PostgreSQL continuam compartilhados.

As redes internas `identity-edge` e `identity-data` separam o acesso pelo proxy do tráfego de banco. Traefik publica a entrada em loopback e Login V2 e API usam portas internas. O Login V2 recebe o PAT criado pelo bootstrap como arquivo em volume somente leitura. Preserve esse volume junto ao PostgreSQL e mantenha a master key usada na inicialização. As imagens oficiais estão fixadas por digest no [Compose de identidade](../../backend/infra/compose.zitadel.yaml).

```mermaid
flowchart LR
    C["Navegador em loopback"] --> T["Traefik"]
    T -->|"HTTP Login V2"| L["Login V2"]
    T -->|"h2c"| Z["ZITADEL API"]
    L --> Z
    Z -->|"identity-data"| P[("PostgreSQL · zitadel_db")]
```

## Inicialização e inspeção

A partir de `backend`, copie `infra/.env.identity.example` para `infra/.env.identity` e preencha os valores locais. Use valores distintos para a senha do banco (`openssl rand -hex 24`), a master key de exatamente 32 caracteres ASCII (`openssl rand -hex 16`) e o segredo de cookie (`openssl rand -hex 32`). Defina um usuário administrativo de teste, senha forte exclusiva e data futura de expiração do PAT, em RFC 3339, com prazo de rotação. Guarde os arquivos de ambiente localmente e restrinja seu acesso. Preserve `infra/.env` com as credenciais do PostgreSQL existente e mantenha o nome do projeto Compose usado pelo back-end.

```powershell
$compose = @('-f','infra/compose.yaml','-f','infra/compose.traefik.yaml','-f','infra/compose.zitadel.yaml','--env-file','infra/.env','--env-file','infra/.env.identity','--profile','identity')
docker compose @compose config --quiet
docker compose @compose up -d --wait --wait-timeout 240
docker compose @compose ps -a
curl.exe --noproxy "*" --resolve auth.localhost:8081:127.0.0.1 -fsS http://auth.localhost:8081/.well-known/openid-configuration
```

Abra `http://auth.localhost:8081/ui/console/` para o console. A descoberta deve informar o issuer exato `http://auth.localhost:8081`. A saúde do Login V2 está em `/ui/v2/login/healthy`. O provisionador e o bootstrap de schema terminam com código zero. Qualquer recuperação deve preservar os volumes e a master key. Uma nova configuração de senha de banco para um papel existente requer rotação explícita.

## Evidências e limitações

Os cinco serviços ficaram saudáveis. O console e a saúde do Login V2 retornaram HTTP 200, o issuer correspondeu ao esperado e o Spring Boot retornou readiness `UP`. O caminho de login sem `authRequest` retornou 400. O fluxo interativo de login em navegador está pendente. As verificações SQL confirmaram propriedade do banco, ausência de privilégios elevados e isolamento entre os bancos da aplicação e de identidade. A API e o Login V2 executaram com UID/GID `10001:10001` e portas internas. O Gitleaks passou na árvore de infraestrutura.

Uma amostra de `docker stats` após a inicialização registrou 73,45 MiB na API, 139,3 MiB no Login V2, 88,11 MiB no PostgreSQL, 255,7 MiB no back-end e 76,36 MiB no Traefik. Os valores representam um instante do ambiente local sem teste de carga.

O primeiro teste com configuração PostgreSQL por campos tentou abrir uma conexão administrativa no bootstrap de schema. A configuração final usa DSN da conta exclusiva e o schema completou com código zero.

O reprovisionamento e a reinicialização da API e do Login V2 preservaram o estado de eventos em `eventstore.events2` e o issuer. O proxy bloqueou `/debug/ready` e `/metrics`. A descoberta manteve o issuer correto durante o teste com valores forjados em `X-Zitadel-Instance-Host`, `X-Zitadel-Public-Host` e `X-Forwarded-Host`.

O Trivy 0.77.0 retornou 9 achados HIGH na imagem da API e 25 HIGH na imagem do Login V2, com zero CRITICAL nas duas. A adoção fora do ambiente local fica bloqueada até tratar os achados do fornecedor. A validação funcional do Compose usa apenas dados sintéticos. Os resultados dessa análise de imagens são independentes da aprovação do [SEC-001](google-jib.md#sec-001--troca-da-imagem-base).

Context7 retornou documentação corrente sem índice exato para 4.22.1. A configuração foi conferida com os arquivos da tag e a documentação oficial. [Compose oficial v4.22.1](https://github.com/zitadel/zitadel/blob/v4.22.1/deploy/compose/docker-compose.yml) · [Banco de dados](https://zitadel.com/docs/self-hosting/manage/database) · [Traefik](https://zitadel.com/docs/self-hosting/manage/reverseproxy/traefik) · [Modos TLS](https://zitadel.com/docs/self-hosting/manage/tls_modes)
