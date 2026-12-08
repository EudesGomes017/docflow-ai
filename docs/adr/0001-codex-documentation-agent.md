# ADR 0001 — Orquestração da documentação com Codex

- Data: 2026-12-08
- Status: Accepted

## Contexto

A documentação precisa acompanhar mudanças verificadas e permanecer rastreável no Git. O responsável solicitou um agente de desenvolvimento especializado e reutilizável, com escopo de escrita controlado e sem dependências de runtime.

## Decisão

Usar Orchestrator–Worker com Codex nativo. O orquestrador valida a implementação, delega um handoff seletivo ao `documentation_agent`, revisa seu resultado e consolida os documentos. A skill `technical-documentation` contém o procedimento e modelos a carregar conforme o caso. No piloto, o worker é executado em sessão somente leitura e o orquestrador integra o Markdown aprovado.

## Alternativas

- Documentação conduzida apenas pelo agente principal. Adotada como fallback quando a delegação não estiver disponível.
- Framework ou serviço externo de agentes. Acrescentaria custo, configuração e persistência sem necessidade demonstrada.

## Consequências

A execução especializada reduz o contexto repassado e deixa um processo auditável. Cada subagente consome a capacidade da sessão e depende de descoberta compatível com o cliente. A revisão pelo orquestrador e as avaliações reduzem o risco de imprecisões. A restrição de caminhos requer sandbox apropriado ou integração do rascunho pelo orquestrador.

## Referências

- [Operação dos agentes de desenvolvimento](../ai/documentation-agents.md)
- [Subagentes do Codex](https://developers.openai.com/codex/subagents)
