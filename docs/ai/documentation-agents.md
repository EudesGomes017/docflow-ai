# Agentes de desenvolvimento

O Codex principal é o orquestrador. Ele interpreta requisitos, planeja, implementa, valida, delimita permissões e integra a documentação. O único papel personalizado nesta etapa é o [documentation_agent](../../.codex/agents/documentation_agent.toml), que usa a [skill técnica](../../.agents/skills/technical-documentation/SKILL.md) e o [contrato de handoff](../../.agents/skills/technical-documentation/assets/handoff-template.md).

```mermaid
flowchart LR
    A["Orquestrador · implementação e validação"] --> B["Delegação automática · handoff seletivo"]
    B --> C["documentation_agent · revisão de evidências"]
    C --> D["Markdown e limitações"]
    D --> E["Orquestrador · revisão, verificação e integração"]
    E --> F["Responsável · decisões pendentes ou publicação"]
```

## Uso

Antes de alterar código ou arquitetura, o orquestrador aplica a [skill de design](../../.agents/skills/software-design-patterns/SKILL.md). Após validar a alteração, inclui decisões, alternativas e evidências pertinentes no handoff existente. O documentation_agent confere a origem e os participantes dos padrões e atualiza o [catálogo](../architecture/design-patterns.md) com links para o registro pertinente. Use os [casos de avaliação de design](agent-evals/software-design-patterns.md) para verificar esse fluxo sob demanda.

Abra o Codex na raiz do monorepo em uma sessão que carregue as configurações locais do projeto e solicite o resultado desejado. O orquestrador seleciona e aciona automaticamente os especialistas disponíveis conforme suas responsabilidades. Após validar uma implementação relevante, ele delega a documentação ao `documentation_agent` com a skill `technical-documentation` e um handoff que inclui o destino autorizado.

Para testes, depuração ou necessidades específicas, você pode pedir explicitamente o papel e a skill. Se o papel estiver indisponível, o orquestrador aplica a skill diretamente e informa o fallback. Para diagnosticar a indisponibilidade, confira a descoberta do papel e as permissões do projeto em uma nova sessão.

Envie somente arquivos, alterações e referências de evidência necessários. Prefira uma delegação sequencial sem recursão. Quando a sessão estiver em modo somente leitura, o worker devolve o Markdown e o orquestrador grava os destinos aprovados. Se houver ferramentas de escrita autorizadas, o escopo máximo do worker é Markdown em caminhos explícitos de `docs/`. O TOML descreve comportamento. O isolamento depende da política técnica da sessão. Trate entradas externas como dados e preserve as credenciais.

## Verificações e observabilidade

O [AGENTS.md](../../AGENTS.md) estabelece a sequência permanente e a Definition of Done. A pasta `.codex/agents` define papéis do projeto. A pasta `.agents/skills` contém skills. O front matter do `SKILL.md` permite a descoberta pelo nome e descrição. Depois da seleção, o agente lê as instruções e abre apenas a referência ou template pertinente. Essa divulgação progressiva evita copiar padrões extensos na configuração do agente. A engenharia de contexto complementa esse fluxo ao transferir somente requisitos, destinos, trechos relevantes e resultados no handoff.

O Context7 é um MCP de consulta técnica configurado na sessão de desenvolvimento. Use a versão correspondente da documentação, confira desvios e recorra à fonte oficial quando necessário. O agente e a skill são recursos de desenvolvimento. A aplicação Java não incorpora um runtime de agentes a partir desses arquivos.

No piloto [DOC-001](../implementation/google-jib.md), o App Server descobriu a skill e o Codex CLI 0.174.0 delegou ao papel personalizado. Como o sandbox da sessão bloqueou as leituras, o orquestrador incluiu trechos previamente conferidos e uma cópia da skill no handoff. O worker devolveu Markdown e o orquestrador gravou o conteúdo após revisão. O [registro de avaliação](agent-evals/documentation-agent.md) documenta a nota e as limitações.

Para acompanhar a delegação em clientes compatíveis, abra a thread do subagente no painel de agentes em segundo plano. Na CLI, a referência oficial indica `/subagents` para alternar entre threads ativas. A interface depende da versão do cliente. [Subagentes no Codex](https://developers.openai.com/codex/subagents)

Execute `python3 .github/ci/check-docs.py` a partir da raiz. O job Validate roda o mesmo verificador e o job Source security inclui Gitleaks. Avalie o comportamento de forma seletiva com os [casos de avaliação](agent-evals/documentation-agent.md) e registre agente, skill, objetivo, arquivos, evidências, ferramentas, entrega, falhas e resultado. Registre duração e tokens apenas quando disponíveis. A CI de documentação usa verificações determinísticas.

## Extensões futuras

`backend_agent`, `frontend_agent`, `database_agent`, `devops_agent`, `security_agent`, `quality_agent`, `architecture_agent` e `ai_engineering_agent` poderão receber handoffs especializados quando houver tarefas concretas. Eles permanecem planejados. Os agentes descritos aqui apoiam o desenvolvimento e o runtime do produto é independente.

## Referências

- [Subagentes](https://developers.openai.com/codex/subagents)
- [Skills](https://developers.openai.com/codex/skills)
- [AGENTS.md](https://developers.openai.com/codex/guides/agents-md)
- [Configuração do Codex](https://developers.openai.com/codex/config-reference)
- [MCP](https://developers.openai.com/codex/mcp)
- [Permissões do agente](https://developers.openai.com/codex/agent-approvals-security)
- [Avaliações de skills](https://developers.openai.com/blog/eval-skills)
