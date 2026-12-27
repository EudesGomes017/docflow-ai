# CI/CD e DevSecOps

## Execução atual

```mermaid
flowchart LR
    Evento["PR para main · push em main · execução manual"] --> Validate["Validate · Wrapper, Actionlint, Compose"]
    Evento --> Source["Source security · Gitleaks e Semgrep"]
    Validate --> Build["Build, test and coverage · Java 25, testes, análise estática e JaCoCo"]
    Build --> SBOM["Boot JAR · CycloneDX · Trivy SCA"]
    SBOM --> Image["Container image / Jib and image scan"]
    Source --> Image
    Image --> Gate["TAR local · Trivy da imagem"]
```

- **Validate** confere a distribuição do Wrapper, os arquivos necessários, os workflows e o Compose com credenciais fictícias. O Compose é renderizado sem iniciar serviços. A política local verifica loopback, rede bridge, perfil, volume, limites e health checks.
- **Source security** verifica o histórico Git com Gitleaks e saída redatada e executa Semgrep com regras versionadas no repositório. As regras próprias do Semgrep são uma cobertura inicial, com revisão humana para controles que dependem de contexto. O Trivy de configuração não identificou arquivos suportados na estrutura atual. O Compose é verificado pelo job Validate e a análise de IaC pelo Trivy passa a fazer parte da CI quando houver arquivos compatíveis.
- **Build, test and coverage** usa Temurin 25, o cache oficial do Gradle e uma execução dos testes. O Testcontainers sobe o PostgreSQL com pgvector. Os testes arquiteturais verificam os módulos existentes. Regras sobre pacotes de domínio ainda ausentes não demonstram isolamento em código inexistente. O job gera o JAR, os relatórios JaCoCo e o SBOM CycloneDX de `runtimeClasspath`, que inclui dependências diretas e transitivas e licenças disponíveis.
- **Container image / Jib and image scan** executa o workflow reutilizável após todos os checks anteriores, no mesmo commit. O Jib gera a tag `sha-<commit>` e o Trivy abre o TAR localmente. O TAR e a imagem não são enviados a um registry nem guardados como artefatos do GitHub.

Os workflows rodam em Ubuntu 24.04 padrão, sem filtros de caminho, com cancelamento de runs obsoletos da mesma ref e `contents: read`. Actions externas são fixadas por SHA e os scanners por digest. O artefato `backend-reports` reúne os relatórios gerados de teste, cobertura, SBOM e análise estática, inclusive quando a etapa de build falha. A retenção é de três dias. Procure a execução em **Actions**, abra o job com falha e revise o log e os artefatos. O GitHub não recebe relatórios brutos de segredos nem depende de SARIF.

## Política dos checks

### Execução por workflow

| Workflow ou job | Gatilho, dependências, passos e falha |
| --- | --- |
| [Back-end CI](../../.github/workflows/backend-ci.yml) | PR para `main`, push em `main` e `workflow_dispatch`. Cancela execução obsoleta da mesma ref. Os jobs usam token somente leitura e checkout sem persistir credenciais. |
| `validate` · 8 min | Checkout, validação do Wrapper, download com SHA-256 do Actionlint, lint, Docker/Compose version e `bash .github/ci/validate.sh`. O script verifica arquivos, Wrapper, sintaxe shell, documentação, Compose renderizado e política Python de exposição e rede. Uma falha encerra a etapa e impede o build. |
| `source_security` · 12 min | Checkout com histórico, Gitleaks com saída redatada e Semgrep com regras locais e rede desabilitada para o contêiner do scanner. Falha de scanner ou achado bloqueante impede a imagem. |
| `build` · 20 min | Aguarda `validate`. Configura Temurin 25 e cache Gradle somente leitura fora da ref `main`. Executa `./gradlew --no-daemon --continue check bootJar cyclonedxDirectBom` em uma única etapa Gradle e roda o Trivy sobre o SBOM após sucesso. A opção `--continue` coleta relatórios de tarefas independentes e mantém o código de saída de falha. Erros em testes, cobertura, gates da análise estática ou SCA fecham o gate. O upload dos relatórios gerados roda se o job não for cancelado. |
| `container` → [Container CI](../../.github/workflows/container-ci.yml) | Aguarda `validate`, `source_security` e `build`. O workflow reutilizável tem apenas `workflow_call`, também com `contents: read`. |
| `image` · 20 min | Checkout, Temurin, cache Gradle, `jibBuildTar` com tag `sha-<commit>` e Trivy sobre o TAR, com timeout de 12 min no scanner. Falha de empacotamento, scanner ou HIGH/CRITICAL bloqueia o job. |

Os YAML implementam os gates. Esta documentação não comprova uma execução hospedada. Para os resultados locais preservados e como interpretá-los, consulte [segurança e testes](../testing/security-and-tests.md).

Compilação, testes, cobertura, análise de segredos, SAST, validação de infraestrutura, SCA e análise da imagem são obrigatórios. Trivy bloqueia todo achado HIGH ou CRITICAL, inclusive dívida existente, enquanto não houver correção ou exceção aprovada. Uma exceção futura exige ID, componente e escopo exatos, justificativa, responsável e vencimento. Nenhuma exceção foi cadastrada. Review de dependências inclui manutenção e avisos de descontinuação do fornecedor, pois a ausência de alerta no Trivy não comprova manutenção ativa.

Leia os relatórios JaCoCo HTML e XML em `backend/build/reports/jacoco/test`. O piso de 81% de linhas deriva da medição inicial de 9 de 11 linhas (81,82%). O bytecode atual não tem branches contabilizáveis pelo JaCoCo. Avalie um piso de branches quando esse indicador tiver uma base mensurável. A meta futura é de 80% nas regras de negócio relevantes, com prioridade para autorização e isolamento. Para falhas de Gitleaks, siga a política de rotação em [SECURITY.md](../../SECURITY.md). Para Semgrep, use o ID, arquivo e linha do log. Para Trivy, identifique a versão corrigida do componente e reexecute os checks após uma atualização autorizada.

### QUALITY-001 · Análise estática Java

| Ferramenta | Escopo e critério | Relatórios sob `backend/build/reports/` |
| --- | --- | --- |
| Checkstyle 14.5.0 | Bloqueia por violações de imports, nomenclatura e espaçamento em `main` e `test`. | `checkstyle/`, HTML e XML |
| PMD 7.30.0 | Bloqueia por regras selecionadas de erros, boas práticas, design e desempenho em `main` e `test`. | `pmd/`, HTML e XML |
| SpotBugs 4.10.5 · plugin Gradle 6.5.15 | Bloqueia por achados de alta confiança no bytecode de `main` e `test`. | `spotbugs/`, HTML e XML |
| CPD 7.30.0 | Reporta duplicações a partir de 100 tokens em `main`. Duplicações são informativas e erros da ferramenta encerram o build com falha. | `cpd/main.xml` |

O ciclo `check` mantém a cobertura JaCoCo, ArchUnit, JUnit e Testcontainers e inclui as sete tarefas de análise. Gitleaks, Semgrep, CycloneDX, Trivy e Jib seguem nos gates existentes. Consulte [regras e decisões de engenharia](../backend/runtime.md#análise-estática-java).

Em Windows com Java 25, as sete tarefas passaram no código original. Uma fixture temporária acionou `AvoidStarImport`, `EmptyCatchBlock` e `NP_ALWAYS_NULL`, com falha nas três tarefas obrigatórias. O CPD registrou uma duplicação de 113 tokens e completou sua tarefa. A fixture foi removida. O Actionlint 1.7.12 verificado por checksum e `git diff --check` passaram.

O `check` completo passou em Linux com Java 25 e Docker, incluindo Testcontainers, ArchUnit, JaCoCo e as sete tarefas de análise. O PMD usou o `jrt-fs.jar` do Java 25 em execução e emitiu um aviso sobre a resolução automática desse caminho. A validação do workflow foi local.

## Executar localmente

No PowerShell, dentro de `backend`, com Docker Desktop Linux ativo:

```powershell
.\gradlew.bat clean check
.\gradlew.bat --continue checkstyleMain checkstyleTest pmdMain pmdTest spotbugsMain spotbugsTest cpdMain
.\gradlew.bat bootJar
.\gradlew.bat jacocoTestReport cyclonedxDirectBom
.\gradlew.bat jibBuildTar
```

Na raiz do projeto, execute `actionlint` e `bash .github/ci/validate.sh` em um ambiente com Python 3, Docker Compose e as três variáveis fictícias mostradas no workflow. Os comandos, versões e digests de Gitleaks, Semgrep e Trivy estão em `.github/workflows/`. Para verificar arquivos ainda sem commit, use também `gitleaks dir --redact=100 --config .gitleaks.toml .`. O scan de histórico da CI opera sobre commits existentes. Para executar a pipeline em Linux, preserve LF no `gradlew` e registre sua permissão de execução no primeiro commit autorizado.

## GitHub privado, branches e custos

A partir de `main`, use branches de funcionalidade, PR e Squash Merge, com Conventional Commits e tags SemVer. Uma vez autorizado, crie o remoto privado na raiz independente do DocFlow AI com `gh repo create EudesGomes017/docflow-ai --private`. Configure a URL como `origin` após confirmar o remoto, revise o staging e publique o primeiro commit somente com autorização. Evite reutilizar o remoto do repositório de estudos.

Em **Settings**, confira a visibilidade privada, habilite squash merge e mantenha as permissões do token em leitura. Quando o plano suportar proteção de `main`, exija PR e os quatro checks exibidos pelo primeiro run, bloqueie exclusão e force push e configure zero aprovações obrigatórias para o mantenedor único. Em repositório privado com GitHub Free, use PRs e verificação manual dos checks como alternativa sem enforcement do servidor. Dependabot roda semanalmente para Gradle, GitHub Actions e Docker Compose. O digest do Jib no build Gradle exige revisão própria quando não for detectado. Npm entra quando o front-end existir.

Consulte **Billing and licensing → Usage** e habilite notificações e orçamento com bloqueio de consumo adicional, quando disponível. O custo depende da franquia da conta, dos minutos somados dos runners e do armazenamento de artefatos. Como teto operacional, os timeouts somam 60 minutos de runner por execução completa. O consumo típico deve ser medido no primeiro run hospedado. Cache, cancelamento e retenção curta limitam consumo. [Franquias do GitHub](https://docs.github.com/en/billing/reference/product-usage-included) · [Proteção de branches](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)

## Evolução do CD para AWS

```mermaid
flowchart LR
    A["GitHub Actions"] --> B["Build e testes"]
    B --> C["Google Jib"]
    C --> D["Trivy"]
    D --> E["Amazon ECR"]
    E --> F["Amazon ECS"]
    F --> G["Application Load Balancer"]
```

Development valida em Compose. Staging promove o digest imutável e aplica migrations compatíveis antes do smoke test. Production promove o mesmo digest com aprovação do responsável, readiness no ALB e rollback para a task definition anterior. Separe build e deploy, preserve compatibilidade do banco com a versão anterior e planeje rollback de dados separadamente.

Quando houver autorização e orçamento, modele ECR, ECS, ALB, RDS PostgreSQL, S3, Secrets Manager, ACM e Route 53 com OpenTofu. Use OIDC do GitHub com AWS IAM e restrinja a confiança por repositório, branch ou ambiente. Segredos são injetados pelo serviço de execução. [OIDC do GitHub para AWS](https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws) · [Amazon ECS](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/Welcome.html)

## Front-end futuro

Quando houver Angular CLI, TypeScript, Angular Material e SCSS, adicionar pipeline com `npm ci`, build de produção, testes unitários, Playwright, acessibilidade, análise de dependências, Semgrep e revisão de segurança Web. Escolher entre imagem e distribuição de arquivos estáticos quando a implantação estiver definida.

## Referências técnicas

- [Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html) e [JaCoCo no Gradle](https://docs.gradle.org/current/userguide/jacoco_plugin.html)
- [Checkstyle](https://checkstyle.sourceforge.io/) · [PMD e CPD](https://docs.pmd-code.org/pmd-doc-7.30.0/pmd_userdocs_cpd.html) · [SpotBugs Gradle](https://github.com/spotbugs/spotbugs-gradle-plugin/releases/tag/6.5.15)
- [Jib Gradle](https://github.com/GoogleContainerTools/jib/tree/v3.5.5-gradle/jib-gradle-plugin) e [CycloneDX Gradle](https://github.com/CycloneDX/cyclonedx-gradle-plugin)
- [Gitleaks](https://github.com/gitleaks/gitleaks), [Semgrep](https://semgrep.dev/docs/) e [Trivy](https://trivy.dev/)
- [Segurança do GitHub Actions](https://docs.github.com/en/actions/reference/security/secure-use) e [configuração do Dependabot](https://docs.github.com/en/code-security/dependabot/working-with-dependabot/dependabot-options-reference)
