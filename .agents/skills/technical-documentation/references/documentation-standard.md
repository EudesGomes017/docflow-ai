# Padrão de documentação

Use caminhos relativos para arquivos do monorepo, símbolos quando relevantes e links oficiais para referências externas. Anote a versão verificada e a origem da evidência. Se um relatório é efêmero ou de rodada anterior, indique isso no documento. Preserve PDFs e especificações aprovadas.

| Tipo | Destino |
| --- | --- |
| Especificação consolidada e fronteiras | `docs/architecture/` |
| Decisão com consequências e alternativas | `docs/adr/NNNN-slug.md` |
| Registro de entregas relevantes | `docs/implementation/` |
| Guia operacional ou por domínio | Área correspondente no índice de `docs/` |

Use data real, identificador, status, contexto e referências à implementação. Quando pertinente, detalhe versões, classes e métodos, configuração, dependências, fluxo, responsabilidades, integrações e trade-offs. Inclua controles de segurança, configuração e operação, comandos com resultados, falhas e limitações quando afetarem o leitor.

Use um diagrama Mermaid conforme a pergunta. Fluxo para etapas, sequência para chamadas, classes para relações entre tipos, ER para dados e estados para ciclos de vida. Use C4 apenas quando o renderizador suportar. Identifique elementos planejados nos rótulos ou legendas. Valide localmente quando houver ferramenta, sem enviar documentos privados a renderizadores externos.

Verifique referências internas, caminhos, comandos e estados. Inspecione o diff após editar. Reutilize a identificação do documento em reexecuções. Em ADRs, registre uma decisão sucessora e vincule a anterior quando houver substituição.
