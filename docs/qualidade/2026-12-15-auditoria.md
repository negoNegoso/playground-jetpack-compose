# Auditoria de qualidade — 15/12/2026

Retrato do repositório na `develop` em `bdd8ce5` (logo após a release v1.2.0)
e o plano para deixar o sistema padronizado, revisado e documentado. Cada item
do plano vira um PR pequeno `feature/*` para a `develop`.

## Retrato

| Módulo | Arquivos (main) | Arquivos de teste |
|---|---|---|
| `engine` | 4 | 1 |
| `designsystem` | 24 | 0 |
| `classroom` | 23 | 17 |
| `updater` | 12 | 1 |
| `app` | 41 | 16 |
| `teacher` | 25 | 6 |

- `./gradlew test`: **202 testes, 0 falhas** (build em ~2,5 min).
- CI (`ci.yml`) só roda testes. Não há lint, formatação nem relatório de
  cobertura.
- `.editorconfig` não existe; o estilo vem só de `kotlin.code.style=official`.

## Achados

### Estrutura e arquitetura — bom

- Separação clara: núcleo sem UI (`engine`, `classroom`, `updater`) e dois apps
  que não dependem um do outro.
- Padrões consistentes (Repository, Strategy, Decorator, Facade, mappers
  puros). Documentados agora em [arquitetura](../arquitetura.md).
- **A corrigir:** `AcademicBreakpointsTest` está em `app/src/test` sob o pacote
  `dev.playground.app.designsystem`, mas testa código do `designsystem`, que
  não tem nenhum teste próprio.

### Estilo solto fora do `designsystem` — dívida média

Valores fixos em telas e componentes dos apps (regra do projeto: telas só
compõem o `designsystem`):

- `app`: `EditorTabsBar` (alturas 44 dp, paddings), `TopBar` (64 dp, logo
  32 dp, espaçamento 10 dp), `StatusBar`, `DiagnosticsPanel` (12 dp),
  `PlaygroundScreen` (árvore 260 dp, painel 160 dp).
- `teacher`: `TeacherTopBar` (repete o `TopBar` do aluno: 64 dp, logo 32 dp),
  `TeacherScreen` (320 dp), `StudentDetailScreen` (420 dp), `CodeViewer`,
  `ProblemsList`, `AnnouncementDialog`, `StudentGrid` (280 dp).
- As duas barras superiores são quase iguais: candidatas a um componente
  `AppTopBar` no `designsystem`.
- **Resolvido no PR de tokens:** medidas viraram `AcademicSizes`, espaçamentos
  novos (`stackXxs`, `stackXs`, `listRowComfortable`) entraram em `AcademicSpacing`
  e a marca das duas barras virou o componente `BrandMark`.
- `ExampleCatalog` usa cores fixas, mas é **código de exemplo para o aluno**,
  não tela do app: fica como está.

### Documentação — melhorando

- README e CONTRIBUTING bons e atuais.
- Faltavam: visão de arquitetura, guias de uso para aluno e professor e
  padrões de código. Entram neste PR.
- KDoc: a maior parte das APIs públicas tem KDoc, mas há lacunas em
  `engine/Model.kt`, `updater` (`UpdateManager`, `Sha256`, instaladores),
  `designsystem` (`AcademicTheme`, `AcademicShapes`) e estados de tela
  (`*UiState`).

### Testes — bom no núcleo, fraco nas bordas

- `classroom` bem coberto (servidor, cliente, carga, resiliência).
- `updater`: 1 arquivo de teste para 12 de código.
- `designsystem`: nenhum teste.
- Cobertura de linhas medida com Kover (PR de cobertura): **51 % no total**;
  `engine` 98 %, `classroom` 94 %, `updater` 73 %, `app` 52 %, `teacher` 22 %,
  `designsystem` 9 %. A parte baixa é quase toda tela Compose.

## Plano (ordem de entrega)

| # | Branch | Conteúdo | Conflito com outras frentes |
|---|---|---|---|
| 1 | `feature/qualidade-documentacao` | Esta auditoria, arquitetura, guias de aluno e professor, padrões de código no CONTRIBUTING. | Nenhum (só docs). |
| 2 | `feature/qualidade-lint` | `.editorconfig`, ktlint no Gradle com *baseline* (só código novo precisa seguir) e job de lint no CI. | Nenhum: a *baseline* evita reformatar arquivos de PRs abertos. |
| 3 | `feature/qualidade-cobertura` | Kover com relatório de cobertura no CI; mover `AcademicBreakpointsTest` para o `designsystem`. | Baixo. |
| 4 | `feature/qualidade-kdoc` | KDoc nas APIs públicas que faltam (`engine`, `updater`, tokens do `designsystem`). | Evita arquivos tocados pelos PRs 19 e 22. |
| 5 | `feature/qualidade-testes-updater` | Testes do `updater` (manifesto, hash, planos de instalação). | Nenhum. |
| 6 | `feature/qualidade-tokens` | Valores fixos das telas viram tokens/componentes do `designsystem` (`AppTopBar` comum). Desenho atualizado no canvas antes. | Depois dos PRs 19 e 22 e da separação do ExamBar. |
| 7 | `feature/qualidade-formatacao` | `ktlintFormat` no código todo e *baseline* zerada. | Por último, com a fila de PRs vazia. |

A próxima release sai pelo gitflow (`release/vX.Y.Z`) quando os itens acima
estiverem na `develop`.
