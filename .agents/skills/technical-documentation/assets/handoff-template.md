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
  "dependencies": [],
  "security_changes": [],
  "executed_commands": [],
  "test_results": [],
  "evidence_references": [],
  "known_limitations": [],
  "related_documents": []
}
```

O worker confirma o contexto no repositório e devolve os documentos ou rascunho, arquivos analisados, evidências utilizadas, divergências, limitações, ferramentas e validações. Informe tempo e tokens apenas se o ambiente os disponibilizar. O orquestrador confere as alterações, registra a avaliação e decide sobre integração ou revisão.
