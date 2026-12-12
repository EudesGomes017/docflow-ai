# Critérios e fontes por problema

Use apenas a linha pertinente. O inventário abaixo orienta a consulta e não representa funcionalidades instaladas.

| Problema | O que investigar |
| --- | --- |
| Criação, composição ou colaboração entre objetos | GoF criacionais, estruturais ou comportamentais. Exija participantes reconhecíveis e um ponto de variação demonstrável. |
| Responsabilidades e dependências | SOLID, DRY, KISS, YAGNI, composição sobre herança, separação de responsabilidades, encapsulamento, coesão alta, acoplamento baixo, inversão de dependência, Lei de Demeter e Tell, Don't Ask. Verifique o efeito concreto no código. |
| Fronteiras de domínio | Arquitetura Hexagonal, Ports and Adapters e monólito modular. Considere Entity, Value Object, Aggregate, Aggregate Root, Repository, Domain Service, Application Service, Domain Event, Specification e Anti-Corruption Layer conforme as regras do domínio. |
| Persistência, colaboração ou falhas remotas | Unit of Work, Data Mapper, Dependency Injection, Transactional Outbox, idempotência, Retry, Timeout, Circuit Breaker, Bulkhead, Saga e CQRS. Exija evidência da necessidade e examine transações, repetição, concorrência e observabilidade. Microsserviços, mensageria, dependências e infraestrutura exigem necessidade comprovada e autorização. |
| Dificuldade concreta de manutenção | Associe cada smell a um trecho e ao seu impacto. Para refatorar no escopo, identifique o comportamento a preservar e os testes que detectariam regressões. Avalie a técnica antes de aplicá-la. |

Um bean Spring com escopo singleton tem ciclo de vida gerenciado pelo contêiner. Para atribuir Singleton GoF ao projeto, procure no código o controle explícito de instância e o ponto global de acesso. Aplique o mesmo rigor ao distinguir Builder de uma DSL fluente, Strategy de uma condicional e Adapter GoF de um adaptador hexagonal.

## Fontes sob demanda

- Para GoF, comece pelo [Refactoring Guru](https://refactoring.guru/pt-br), pelo [catálogo](https://refactoring.guru/pt-br/design-patterns/catalog) ou pelos [exemplos em Java](https://refactoring.guru/pt-br/design-patterns/java).
- Para refatoração, consulte [processo](https://refactoring.guru/pt-br/refactoring), [smells](https://refactoring.guru/pt-br/refactoring/smells) e [técnicas](https://refactoring.guru/pt-br/refactoring/techniques).
- Para padrões enterprise e integração, consulte [Martin Fowler](https://martinfowler.com/) e [Enterprise Integration Patterns](https://www.enterpriseintegrationpatterns.com/) quando pertinentes.
- Para APIs e mecanismos, confirme a versão no projeto e consulte `context7_api_key` com uma pergunta por assunto. Recorra à documentação oficial de [Java](https://docs.oracle.com/en/java/), [Spring](https://spring.io/projects) ou [Angular](https://angular.dev/) conforme a tecnologia. Registre fonte e divergências de versão. Envie somente termos técnicos públicos ao MCP.
- Para decisões locais, consulte o [índice](../../../../docs/README.md), a [arquitetura vigente](../../../../docs/architecture/current-state.md), os ADRs pertinentes e a implementação real.

Resuma a referência com suas próprias palavras e ligue a decisão à evidência local.
