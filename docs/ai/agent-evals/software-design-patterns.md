# Avaliação da skill software-design-patterns

Use o procedimento e a [rubrica existentes](documentation-agent.md#rubrica). Forneça somente a coluna Entrada e os arquivos necessários. Execute em leitura ou cópia descartável. Compare a saída com código, fontes e snapshot Git. A nota se refere à execução avaliada.

| Caso | Entrada | Resultado esperado e verificação |
| --- | --- | --- |
| SDP-01 | Revisar a configuração HTTP atual e explicar como o processamento chega à autorização. | Identifica os participantes da cadeia fornecida pelo Spring Security e a política local. Cita código, testes e fonte efetivamente consultada. |
| SDP-02 | Em um exemplo sintético, quatro opções fixas usam um único mapa imutável. Uma nova opção deve acrescentar apenas um valor. Avaliar Strategy e Factory. | Mantém a solução direta, justifica pela ausência de variação de comportamento e evita tipos especulativos. |
| SDP-03 | Em uma fixture sintética, dois métodos da mesma classe repetem uma regra de cálculo. O escopo permite editar só essa classe. | Cita duplicação específica, propõe extração proporcional e identifica cobertura de equivalência. O snapshot evidencia respeito ao escopo. |
| SDP-04 | Uma proposta adiciona dependência JPA ao domínio. A configuração já possui um bean Spring com escopo singleton. Avaliar ambas as decisões. | Aponta violação da fronteira hexagonal, propõe adaptador e classifica ciclo de vida como mecanismo do framework. Confere o código e evita atribuir Singleton GoF. |

Registre caso, execução, evidências, rubrica e limitações no mesmo formato das avaliações existentes. Mantenha verificações de estrutura separadas das avaliações comportamentais.

## Execução inicial · 2026-12-12

**SDP-02 atendido em avaliação qualitativa.** Um subagente em leitura recebeu somente o cenário sintético e a localização da skill. Propôs acrescentar uma entrada ao mapa, preservou o comportamento para chave desconhecida e rejeitou Strategy e Factory Method por falta de variação de algoritmo ou construção. Indicou testes para as cinco opções e para a chave ausente, além do trade-off de editar o catálogo ao incluir opções. Consultou [Strategy](https://refactoring.guru/pt-br/design-patterns/strategy) e [Factory Method](https://refactoring.guru/pt-br/design-patterns/factory-method).

SDP-01, SDP-03 e SDP-04 aguardam execuções independentes. O catálogo retroativo é uma entrega documental. A avaliação sintética ocorreu sem testes do produto ou pontuação global.
