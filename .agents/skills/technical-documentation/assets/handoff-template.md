# Contrato de handoff

Envie apenas dados relativos à tarefa. Use listas vazias para itens ausentes e descreva lacunas materiais em `known_limitations`. Identifique a evidência de cada resultado e informe os caminhos autorizados para escrita. Transmita pelo mecanismo nativo do Codex.

```json
{
  "task_id": "",
  "title": "",
  "objective": "",
  "status": "",
  "scope": [],
  "authorized_documents": [],
  "changed_files": [],
  "architectural_decisions": [],
  "design_patterns": [],
  "architectural_patterns": [],
  "design_principles": [],
  "considered_alternatives": [],
  "design_tradeoffs": [],
  "refactorings": [],
  "dependencies": [],
  "security_changes": [],
  "executed_commands": [],
  "test_results": [],
  "evidence_references": [],
  "source_references": [],
  "known_limitations": [],
  "related_documents": []
}
```

Preencha os campos de design quando pertinentes. Identifique cada item por um nome curto e estável. Em padrões, informe categoria, origem, problema, justificativa e participantes. Em alternativas, trade-offs e refatorações, indique a decisão relacionada e seu impacto. Em `evidence_references`, use arquivos, símbolos e resultados identificáveis. Em `source_references`, use referências consultadas com versão quando aplicável. Relacione os itens por nome e mantenha cada evidência em um único lugar. Handoffs anteriores continuam aceitos sem os campos novos.

O worker confirma o contexto no repositório e devolve os documentos ou rascunho, arquivos analisados, evidências utilizadas, divergências, limitações, ferramentas e validações. Informe tempo e tokens apenas se o ambiente os disponibilizar. O orquestrador confere as alterações, registra a avaliação e decide sobre integração ou revisão.
