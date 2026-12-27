# AUTH-003 — Cliente OIDC no Spring Security

O perfil opcional `oidc-local` integra o módulo `identity` do back-end ao cliente confidencial ZITADEL provisionado na AUTH-002. O perfil usa HTTP em loopback para desenvolvimento com dados sintéticos. A configuração YAML dos cookies e das credenciais aplica-se apenas com `oidc-local` ativo e `prod` inativo. Os perfis existentes podem iniciar independentemente do ZITADEL. [ZITADEL local e cliente AUTH-002](zitadel-local.md)

## Design Patterns e decisões de engenharia

O adaptador web do módulo `identity` configura uma cadeia Spring Security para `/api/**`. A cadeia da infraestrutura operacional continua servindo as rotas de saúde. O Spring Modulith verifica a fronteira do módulo. A autenticação e a projeção do identificador do usuário são responsabilidades do adaptador web e da biblioteca, sem necessidade de um serviço de domínio ou de persistência adicional. [Configuração de segurança OIDC](../../backend/src/main/java/br/com/docflow/identity/infrastructure/web/OidcSecurityConfiguration.java) · [Fronteira do módulo](../../backend/src/main/java/br/com/docflow/identity/package-info.java)

A integração reutiliza o [Reverse Proxy](traefik.md#design-patterns-e-decisões-de-engenharia). No Docker, o Spring acessa `http://traefik:8083` apenas para o POST de token e os GETs de JWKS e UserInfo. Essa porta interna fica fora dos bindings publicados. O proxy encaminha essas chamadas por h2c e mantém o host público do provedor. O issuer validado pelo Spring continua sendo `http://auth.localhost:8081`. Os endpoints são registrados explicitamente, de modo que o back-end inicia sem consultar o provedor na inicialização e o Traefik pode aguardar o healthcheck do back-end. Mudanças nos caminhos oficiais do provedor exigem revisar o registro do cliente e as rotas internas juntos. [Rotas do ZITADEL](../../backend/infra/zitadel/routes.yaml)

```mermaid
sequenceDiagram
    participant B as Navegador
    participant S as Spring Security
    participant Z as ZITADEL
    B->>S: GET /api/oauth2/authorization/zitadel
    S-->>B: 302 para o issuer público com state, nonce e PKCE S256
    B->>Z: Autorização pelo Login V2
    Z-->>B: Redirecionamento com código
    B->>S: GET /api/login/oauth2/code/zitadel
    S->>Z: Troca de código, secret basic e code verifier pelo proxy interno
    S->>Z: Consulta de chaves e UserInfo quando aplicável
    S-->>B: Rotação do identificador da sessão e redirecionamento
    B->>S: GET /api/v1/me
    S-->>B: 200 com subject
    B->>S: GET /api/v1/csrf
    S-->>B: Nome do cabeçalho e token CSRF
    B->>S: POST /api/logout com cabeçalho CSRF
    S-->>B: 204 e sessão local invalidada
```

O cliente usa Authorization Code, `client_secret_basic`, PKCE S256 e escopos `openid profile email`. O Spring valida state, nonce, issuer, audiência, assinatura e expiração. O callback fixo é `http://app.localhost:8081/api/login/oauth2/code/zitadel`. A sessão HTTP em memória guarda os tokens no servidor, usa cookie HttpOnly com SameSite=Lax e troca seu identificador após a autenticação. O endpoint `/api/v1/me` retorna apenas `subject` e envia `Cache-Control: no-store`. Rotas de negócio fora da lista explícita são negadas. [Cliente OAuth2 no Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/authorization-grants.html)

Para encerrar a sessão local, o cliente autenticado lê `headerName` e `token` de `GET /api/v1/csrf` e envia o valor no cabeçalho correspondente em `POST /api/logout`. Um POST sem CSRF recebe 403. O logout remove a sessão da aplicação, enquanto a sessão do provedor pode continuar ativa para um novo login.

## Inicialização local

Use a mesma instância, o nome do projeto Compose e os arquivos de ambiente da AUTH-001. Preserve `~/.docflow-auth002/client.json` com as permissões da AUTH-002. No PowerShell em `backend`, gere o TAR da imagem com `.\gradlew.bat jibBuildTar`. No Bash do WSL, a partir do mesmo diretório, carregue a imagem no Docker usado pelo projeto e exporte as credenciais somente no subshell da execução:

```bash
(
  set -euo pipefail
  docker load -i build/jib-image.tar
  mapfile -t client < <(python3 - <<'PY'
import json
from pathlib import Path

registration = json.loads((Path.home() / ".docflow-auth002/client.json").read_text())
print(registration["clientId"])
print(registration["clientSecret"])
PY
  )
  export DOCFLOW_OIDC_CLIENT_ID="${client[0]:?Client ID ausente}"
  export DOCFLOW_OIDC_CLIENT_SECRET="${client[1]:?Client secret ausente}"
  compose=(docker compose -f infra/compose.yaml -f infra/compose.traefik.yaml
    -f infra/compose.zitadel.yaml -f infra/compose.oidc.yaml
    --env-file infra/.env --env-file infra/.env.identity --profile identity)
  "${compose[@]}" config --quiet
  "${compose[@]}" up -d --wait --wait-timeout 240
)
```

Abra `http://app.localhost:8081/api/oauth2/authorization/zitadel` no navegador para iniciar o login. Se o acesso partir do Windows com o Docker no WSL, a navegação depende da conectividade de loopback entre os dois ambientes. O HTTP e o armazenamento de sessões em memória são escolhas locais. HTTPS, gerenciamento de sessão entre réplicas e registro separado de cliente em ambiente remoto permanecem decisões futuras.

## Evidências e pendências

- Os testes automatizados direcionados passaram no Windows. O provedor sintético exercitou o fluxo de código, PKCE S256, `client_secret_basic`, proteção CSRF e rotação e invalidação da sessão. As verificações rejeitaram callback com state inválido e tokens com issuer, audiência, expiração, nonce ou assinatura inválidos. [Testes de identidade](../../backend/src/test/java/br/com/docflow/IdentityOidcTests.java)
- O TAR Jib, a validação do Compose e o script de validação do repositório passaram. O scan Trivy do SBOM de runtime encontrou zero achados HIGH ou CRITICAL. No Compose integrado, os serviços ficaram saudáveis e `GET /api/v1/me` sem sessão retornou 401.
- O usuário sintético regular chegou à troca obrigatória de senha. A credencial existente foi preservada. Uma segunda tentativa no Chrome com outra conta sintética atingiu o timeout antes do campo de senha. A conclusão do fluxo no navegador e a repetição do `check` completo estão pendentes. A execução concorrente anterior teve um timeout no teste de saúde HTTP.

## Roteiro manual no navegador

1. Em uma janela privada, acesse `http://app.localhost:8081/api/v1/me` e confira o status 401 na aba de rede.
2. Abra `http://app.localhost:8081/api/oauth2/authorization/zitadel` e autentique-se com uma conta sintética habilitada. Confira `code_challenge_method=S256` na requisição de autorização e o retorno para `/api/v1/me` com HTTP 200 e apenas `subject` no JSON.
3. No console do navegador em `app.localhost:8081`, execute o bloco a seguir. Ele deve exibir 403 para a tentativa de logout sem CSRF, 204 para o logout protegido e 401 para a nova consulta à identidade.

```javascript
const rejected = await fetch('/api/logout', { method: 'POST' });
const csrf = await (await fetch('/api/v1/csrf')).json();
const logout = await fetch('/api/logout', {
  method: 'POST',
  headers: { [csrf.headerName]: csrf.token }
});
const identity = await fetch('/api/v1/me');
console.log(rejected.status, logout.status, identity.status);
```

Registre somente os status e o resultado do fluxo. Preserve senhas, cookies, tokens, código de autorização, state e nonce na sessão de teste.
