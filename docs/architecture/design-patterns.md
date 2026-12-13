# Design Patterns e decisões de engenharia

Este catálogo registra padrões e princípios sustentados pelo código atual do DocFlow AI. Ao mudar um padrão, atualize a entrada correspondente com a evidência e um link para o registro de implementação. Use o [modelo de design](../../.agents/skills/software-design-patterns/assets/design-decision-template.md) para detalhar decisões nas entregas.

## Chain of Responsibility na segurança HTTP

**Categoria e origem.** Padrão comportamental GoF fornecido pelo Spring Security e usado por configuração. Uma cadeia de filtros distribui o processamento de uma requisição entre etapas que podem continuar ou interromper o fluxo. [Conceito no Refactoring Guru](https://refactoring.guru/pt-br/design-patterns/chain-of-responsibility) · [Código do Spring Security 7.0.2](https://github.com/spring-projects/spring-security/blob/7.0.2/web/src/main/java/org/springframework/security/web/FilterChainProxy.java)

**Problema e escolha.** A aplicação precisa publicar três probes de saúde e negar as demais rotas. A política fica em `HttpSecurityConfiguration.securityFilterChain`, no pacote `br.com.docflow.operations.infrastructure.web`. O método configura `HttpSecurity` para permitir apenas GET dos probes e negar por padrão. O Spring fornece `FilterChainProxy`, que seleciona a cadeia, e os filtros que aplicam a política. O Actuator responde pelos dados de saúde após a autorização. [Configuração Java](../../backend/src/main/java/br/com/docflow/operations/infrastructure/web/HttpSecurityConfiguration.java) · [Registro de execução do back-end](../backend/runtime.md)

```mermaid
flowchart LR
    A["Requisição HTTP"] --> B["Spring Security · FilterChainProxy"]
    B --> C["Filtros da SecurityFilterChain"]
    C -->|GET de saúde autorizado| D["Actuator"]
    C -->|Acesso negado| E["Resposta de segurança"]
```

**Alternativa e trade-off.** Nesta análise retroativa, um filtro próprio foi considerado como alternativa. A configuração nativa reaproveita a ordem dos filtros e o tratamento da cadeia, evita duplicar a lógica de segurança e concentra a política de acesso. A ordem do processamento e a seleção de cadeias ficam a cargo do framework. Mudanças futuras nessas regras exigem checagem por requisições reais. A distribuição das responsabilidades entre filtro, política e endpoint ilustra responsabilidade única e separação de responsabilidades.

**Verificação.** `reportsHealthWithoutInternalDetails` cobre os três GETs autorizados e o conteúdo público da resposta. `deniesOtherRoutes` verifica 403 sem cookie em GETs de outras rotas selecionadas. Esses testes exercitam o comportamento HTTP, enquanto o código do Spring fundamenta a identificação do padrão. [DocFlowApplicationTests](../../backend/src/test/java/br/com/docflow/DocFlowApplicationTests.java) · [Testes e evidências históricas](../testing/security-and-tests.md)

## Monólito modular e fronteiras hexagonais

**Categoria e origem.** Arquitetura do projeto. O back-end opera como uma aplicação Spring Boot, com `operations` declarado como módulo sem dependências autorizadas de outros módulos. A configuração de segurança reside em sua infraestrutura web. O arranjo preserva uma única unidade de execução e permite declarar limites entre módulos à medida que surgirem responsabilidades novas. [DocFlowApplication](../../backend/src/main/java/br/com/docflow/DocFlowApplication.java) · [Declaração do módulo](../../backend/src/main/java/br/com/docflow/operations/package-info.java) · [Estado arquitetural](current-state.md)

**Alternativa e trade-off.** Separar a infraestrutura web em outra aplicação adicionaria comunicação e operação distribuídas ao escopo atual. O módulo no mesmo processo reduz esse custo. Em contrapartida, a proteção das fronteiras depende da verificação estrutural e da disciplina sobre as dependências. A configuração HTTP isolada em `operations.infrastructure.web` demonstra separação de responsabilidades. As regras hexagonais preparam a inversão de dependências nas futuras camadas de negócio.

**Verificação e limite.** `ArchitectureTests.verifiesModuleBoundaries` exige a presença de `operations` e verifica os módulos detectados. `enforcesHexagonalDependencyDirection` registra regras para os pacotes `domain` e `application` e aceita conjuntos vazios. A configuração web e as regras arquiteturais são visíveis hoje. Portas e casos de uso de negócio ainda serão introduzidos quando houver domínio implementado. [ArchitectureTests](../../backend/src/test/java/br/com/docflow/ArchitectureTests.java) · [Organização do back-end](../backend/runtime.md#organização-e-arquivos-java)

## Escopo da análise

A análise foi estática e consultou o código, testes existentes e registros vinculados. Nenhum teste Java foi executado nesta tarefa. O Context7 retornou a documentação da série 7.0 ao consultar a versão 7.0.2 do Spring Security. O mecanismo da cadeia foi confirmado no código oficial da tag 7.0.2. A inspeção encontrou configuração do mecanismo do framework e decisões arquiteturais locais. Os arquivos de produção inspecionados não forneceram evidência de uma implementação GoF própria. [Arquitetura servlet do Spring Security](https://docs.spring.io/spring-security/reference/7.0/servlet/architecture.html) · [Tag 7.0.2](https://github.com/spring-projects/spring-security/tree/7.0.2)

## Reverse Proxy de desenvolvimento

O Traefik encaminha requisições HTTP locais por domínio e caminho ao back-end no perfil opcional. O [registro INFRA-003](../implementation/traefik.md#design-patterns-e-decisões-de-engenharia) descreve o fluxo, a diferença entre proxy e distribuição de carga e os trade-offs.
