# ADR 0002 — Traefik como entrada HTTP local

- Data: 2026-12-12
- Status: Accepted

## Contexto

O INFRA-003 solicita uma entrada Web local para o DocFlow AI, adequada ao Compose existente e à evolução para Angular, ZITADEL e AWS ALB. O back-end precisa preservar o modo direto de desenvolvimento e as regras de autorização atuais.

## Decisão

Usar Traefik Proxy 3.8.2 com imagem fixada por digest, File Provider e configurações estática e dinâmica separadas. Oferecer um perfil Compose opcional, com HTTP em `app.localhost:8081`, publicado apenas em `127.0.0.1`. Reserve `auth.localhost` para futura integração ZITADEL, sem rota ativa. O proxy usa a rede existente e remove a publicação direta do back-end no modelo combinado.

## Histórico da decisão

- 2026-12-12 · INFRA-003. A decisão inicial previa terminação TLS no Traefik e certificados locais, validados com uma CA temporária.
- 2026-12-12 · INFRA-003-FIX. A decisão foi revista para HTTP exclusivo em loopback, removendo o listener HTTPS, o redirecionamento e a montagem de certificados da configuração local. HTTPS permanece planejado para produção.

## Alternativas

- **Acesso direto ao Spring Boot.** Adequado para depuração isolada, preservado por `bootRun`. Centralizar a futura entrada de vários serviços nesse processo exigiria definir configuração de proxy e operação de borda junto da aplicação.
- **NGINX ou Caddy.** Alternativas viáveis para roteamento e TLS. Traefik atende a escolha do INFRA-003 e permite organizar entrypoints, middlewares e serviços de modo declarativo e separado do Compose.
- **Traefik com Docker Provider.** A descoberta automática tem valor com muitos serviços. Para as duas rotas atuais, o File Provider permite inspeção direta e evita conceder acesso à API do Docker.
- **ALB já no desenvolvimento.** Tem equivalência funcional parcial com a borda local. Exigiria provisionamento e operação AWS, fora do ambiente local e desta tarefa.

## Consequências

A borda local centraliza o roteamento e permite exercitar regras próximas às de um futuro ALB. O perfil combinado limita a entrada web publicada ao Traefik. PostgreSQL e Jib mantêm suas responsabilidades. O ambiente passa a exigir um contêiner a mais, compatibilidade com merge do Compose e revisão periódica do digest. O HTTP de desenvolvimento fica restrito ao loopback e à rede Docker e deve transportar somente dados sintéticos. Para produção, planeje terminação TLS com listeners separados, certificados gerenciados e decisão própria sobre TLS interno, confiança nos cabeçalhos e health checks. Na AWS, considere ALB com certificado do ACM.

## Referências

- [Registro INFRA-003 e configuração operacional](../implementation/traefik.md)
- [Traefik File Provider](https://doc.traefik.io/traefik/reference/install-configuration/providers/others/file/)
- [Docker Compose merge](https://docs.docker.com/reference/compose-file/merge/)
- [AWS ALB](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/introduction.html)
