---
name: software-design-patterns
description: >
  Avalia decisões de design, padrões de projeto e refatorações no DocFlow AI.
  Use antes de implementar ou alterar código relevante e em evolução
  arquitetural, revisão de código e refatoração.
---

# Design de software no DocFlow AI

1. Antes de editar, identifique o problema de negócio, os requisitos e o comportamento que precisa continuar funcionando. Leia o código, os testes e apenas os documentos arquiteturais pertinentes. Localize responsabilidades, dependências, acoplamento e pontos reais de variação.
2. Compare a solução direta com os padrões plausíveis e com os mecanismos nativos do framework. Consulte [critérios e fontes](references/design-review.md) sob demanda. Use o Refactoring Guru para GoF e refatoração e o Context7 para verificar APIs, configuração e versão. Se a consulta falhar ou a versão divergir, recorra à fonte oficial e registre a limitação.
3. Registre antes da implementação a escolha, a alternativa plausível e as consequências. Escolha a menor solução que preserve as fronteiras hexagonais e do Spring Modulith, segurança, integridade, concorrência e isolamento multi-tenant. Evite interfaces sem responsabilidade concreta, delegação vazia e duplicação de mecanismos nativos.
4. Em revisão ou refatoração, cite o trecho, o efeito observável do smell e a técnica proporcional. Preserve o comportamento com testes pertinentes e mantenha a mudança no escopo autorizado. Em revisão somente leitura, entregue achados e propostas.
5. Verifique decisões e testes depois da implementação. Use o [modelo de registro](assets/design-decision-template.md) para a seção **Design Patterns e decisões de engenharia** e transfira só os dados pertinentes pelo [handoff existente](../technical-documentation/assets/handoff-template.md).

Identifique a categoria e a origem de cada padrão. Registre separadamente as alternativas descartadas e os princípios aplicados. Quando uma solução direta bastar, explique por quê. Em tarefas puramente documentais ou administrativas, indique quando a análise de padrões de código for inaplicável.
