# Segurança, testes e leitura de evidências

| Controle | Problema, implementação e forma de verificação |
| --- | --- |
| HTTP com negação padrão | A [cadeia Spring Security](../../backend/src/main/java/br/com/docflow/operations/infrastructure/web/HttpSecurityConfiguration.java) libera apenas GET dos probes. [DocFlowApplicationTests](../../backend/src/test/java/br/com/docflow/DocFlowApplicationTests.java) verifica respostas de saúde sem detalhes e rejeição das outras rotas sem cookie. |
| Isolamento operacional | Loopback no host, Actuator limitado, usuário não root no Jib e restrições do Compose reduzem exposição. Valide a configuração com `docker compose config` e o gate de infraestrutura. |
| Privilégios e contexto JDBC | A [suíte PostgreSQL](../../backend/src/test/java/br/com/docflow/PostgresPersistenceTests.java) testa migrations, papéis mínimos, fixture RLS, vetores, reutilização de conexão e separação de liveness/readiness quando o banco falha. |
| Fronteiras | [ArchitectureTests](../../backend/src/test/java/br/com/docflow/ArchitectureTests.java) usa `ApplicationModules.verify()` e regras ArchUnit. `allowEmptyShould(true)` permite a base sem domínio ou aplicação. A aprovação atual comprova o módulo existente e a presença das regras. |
| Segredos, código e cadeia | Gitleaks procura segredos, Semgrep verifica regras estáticas locais e Trivy examina SBOM e TAR. O [guia de CI/CD](../devops/ci-cd.md) descreve o bloqueio por HIGH/CRITICAL. |

```mermaid
flowchart LR
    C["Código e configuração"] --> T["JUnit · Spring e Testcontainers"]
    C --> A["ArchUnit e Modulith"]
    C --> S["Gitleaks, Semgrep e Trivy"]
    T --> E["Relatórios com escopo explícito"]
    A --> E
    S --> E
```

## Evidência disponível

Os XML locais de `backend/build/test-results/test/` registraram **15 casos**, com zero falhas e erros: 2 arquiteturais, 9 HTTP e 4 de persistência. A medição anterior JaCoCo registrou 9/11 linhas e nenhum branch contabilizável. Os relatórios locais de Trivy do SBOM e imagem registraram **32 IDs HIGH e 11 CRITICAL distintos** em Java. O relatório do TAR registra esses mesmos IDs mais de uma vez e zero HIGH/CRITICAL entre os pacotes Ubuntu na amostra disponível. Esses achados acionariam o bloqueio configurado na CI. Nenhuma suíte Java, scan de vulnerabilidades ou execução hospedada foi iniciada para elaborar este guia.

Use `./gradlew check` no back-end quando precisar reproduzir os testes, com Docker disponível para Testcontainers. Consulte o XML para contagens, o HTML para falhas por caso e o JaCoCo para linhas/branches instrumentados. Um relatório de cobertura ou achado zero em um scanner tem escopo limitado. Os controles de autorização de negócio, sessão, CSRF validado em fluxo autenticado e isolamento com usuários reais continuam planejados.

[OWASP ASVS](https://asvs.owasp.org/) · [ArchUnit](https://www.archunit.org/userguide/html/000_Index.html) · [JaCoCo](https://www.jacoco.org/jacoco/trunk/doc/)
