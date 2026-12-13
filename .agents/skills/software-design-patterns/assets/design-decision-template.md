# Design Patterns e decisões de engenharia

**Antes da mudança.** Problema, comportamento a preservar, responsabilidades, acoplamento e variação observada. Compare solução direta, mecanismo nativo e alternativas pertinentes. Registre escolha, justificativa, consequências e referência.

**Após a mudança.** Para cada padrão aplicado, registre:

- Nome, categoria, conceito e origem (próprio, framework ou reutilizado do projeto).
- **Quando utilizar.** Descreva os sinais concretos que justificam o padrão e use um exemplo do problema atendido.
- **Quando não utilizar.** Explique em quais situações o custo ou a complexidade deixam de compensar. Identifique a solução mais simples ou o mecanismo nativo adequado nesses casos.
- **Como funciona.** Descreva o fluxo passo a passo, dos dados de entrada ao resultado. Mostre quem inicia a interação, como os participantes colaboram e onde o comportamento pode variar ou o fluxo pode terminar, conforme o padrão.
- Problema resolvido, justificativa e participantes com suas responsabilidades.
- Implementação com classes, métodos, pacotes e arquivos como evidência.
- **Diagrama Mermaid, quando relevante.** Use sequência para interações, fluxo para decisões ou classes para relações estruturais. Represente os participantes e caminhos observados na implementação e reutilize um diagrama existente por link se ele já explicar o fluxo.
- Alternativas descartadas e motivos, benefícios, desvantagens e trade-offs.
- Princípios SOLID relacionados, quando aplicáveis.
- Testes que cobrem o comportamento, resultados observados ou limitações, e referência consultada.

Registre princípios aplicados separadamente. Se a solução direta bastou, indique a razão. Para refatoração, associe smell, evidência, técnica, preservação de comportamento e teste. Use referências do handoff sem duplicar registros. Em mudança documental ou administrativa, indique quando a análise de padrões de código for inaplicável.

Mantenha a explicação completa na documentação específica da implementação. No catálogo, registre o nome, um resumo curto e o link para a seção que concentra a explicação. Se outra implementação reutilizar o padrão, vincule a explicação existente e detalhe apenas o uso local e suas diferenças.
