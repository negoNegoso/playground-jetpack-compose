# Como contribuir (gitflow)

O repositório segue um gitflow simples. A `main` é sempre a versão publicada;
o trabalho do dia a dia fica na `develop`.

## Branches

| Branch | Para quê | Sai de | Volta para |
|---|---|---|---|
| `main` | Só versões publicadas. Recebe apenas `release/*` e `hotfix/*`, sempre por PR. | — | — |
| `develop` | Integração do dia a dia. | `main` | — |
| `feature/<nome>` | Uma etapa ou bug. | `develop` | `develop` (PR) |
| `release/vX.Y.Z` | Preparar uma versão: teste regressivo e aceite. | `develop` | `main` (PR) e depois `develop` |
| `hotfix/<nome>` | Correção urgente em produção. | `main` | `main` (PR) e `develop` |

## Fluxo do dia a dia

1. `git switch develop && git pull`
2. `git switch -c feature/<nome>`
3. Commits, testes (`./gradlew test`) e push.
4. Abrir PR para a **develop**. Entra com CI verde e revisão.

## Publicar uma versão

1. Criar `release/vX.Y.Z` a partir da `develop` (`X.Y.Z` segue a regra abaixo).
2. Fazer o teste regressivo e a aceitação nessa branch.
3. Abrir PR `release/vX.Y.Z` -> `main` e fazer o merge.
4. O workflow **Gitflow** cria a tag `vX.Y.Z` sozinho e o workflow **Instaladores**
   publica a Release com os instaladores e o `atualizacao.json` assinado (segredo
   `UPDATE_SIGNING_KEY`; sem ele a Release não sai, ver [segurança](docs/seguranca.md)).
5. O merge back leva a `main` para a `develop` sozinho. Se houver conflito,
   o workflow abre um PR `main` -> `develop` para resolver.

Se a tag foi criada mas a Release não saiu (por exemplo, um build que falhou),
não crie a tag de novo: vá em *Actions* > *Instaladores* > *Run workflow*,
escolha a tag `vX.Y.Z` no campo da branch e rode. O workflow refaz os
instaladores e publica a Release dessa tag.

## Correção urgente (hotfix)

1. `git switch main && git switch -c hotfix/<nome>`
2. Corrigir, testar e abrir PR para a **main**.
3. Depois do merge, o workflow cria a próxima tag de patch (por exemplo `v1.2.1`)
   e publica a Release. O merge back leva a correção para a `develop`.

## Versões

- **Maior** (`2.0.0`): mudança de protocolo, que recusa versões antigas.
  Toda mudança em `ClassroomProtocol.VERSION` pede release de versão maior.
- **Menor** (`1.2.0`): funcionalidade nova.
- **Patch** (`1.2.1`): correção.

**Protocolo:** a versão atual é a **7** (release v3.0.0). A 7 deixa o mesmo
aluno em várias provas abertas ao mesmo tempo: vários `ExamStarted` convivem,
cada um com seu `examId`, e a reconexão reenvia todas as provas abertas do
aluno (e `ExamEnded` das encerradas sem entrega). A 6 (v2.0.0) trocou
`ExamInfo.files` por `ExamInfo.questions` e criou `TeacherMessage.ExamImage`. A cada mudança incompatível, suba `VERSION`, escreva no
KDoc o que mudou e faça a release maior.

A tag é sempre `v` + versão. Não é possível criar a mesma tag duas vezes: o
workflow falha se ela já existir, então suba a versão.

## Padrões de código

A visão geral dos módulos e camadas está em
[docs/arquitetura.md](docs/arquitetura.md).

### Organização

- Núcleo sem UI (`engine`, `classroom`, `updater`) não importa Compose de
  interface. Regra nova de rede ou prova vai para `classroom`, não para os apps.
- Nos apps: `ui` (Composables sem estado) → ações → `presentation`
  (ViewModel/Controller com `StateFlow` de estado imutável). Regra de
  exibição fica em mapeadores puros (`*Mapper`), testáveis sem Compose.
- Visual só pelo `designsystem`: cor, tipografia, espaçamento, formas e
  breakpoints vêm de `AcademicTheme`; alturas de barras, larguras de painéis e
  limites de diálogos vêm de `AcademicSizes`. Nada de `NN.dp` solto nas telas. Componente novo entra primeiro no
  catálogo do canvas de design, depois no `designsystem`, com o mesmo nome.
- Toda tela e componente precisa funcionar em janela pequena, usando os
  breakpoints de `AcademicBreakpoints`.

### Nomes

- Pacotes por funcionalidade (`workspace`, `exam`, `classroom`), não por tipo.
- Sufixos: `*UiState` (estado de tela), `*Mapper` (estado → exibição),
  `*Controller`/`*ViewModel` (orquestração), `*Registry` (estado do servidor),
  `*Repository` (persistência).
- Código e nomes em inglês; textos da interface, KDoc e documentação em
  português.

### Documentação

- KDoc em toda classe, interface e função pública: o que faz e por quê, não
  como. Parâmetros só quando o nome não basta.
- Mudança de comportamento visível atualiza README, os guias em
  [`docs/guias`](docs/guias) e, se for visual, o canvas de design.
- Etapa grande ganha desenho em `docs/superpowers/specs` e plano em
  `docs/superpowers/plans`.

### Testes

- TDD: escreva o teste que falha primeiro.
- Regras puras (mapeadores, protocolo, regras de prova) com testes unitários;
  rede com servidor e cliente em loopback; telas com testes de UI do Compose
  em janela grande e pequena.
- `./gradlew test` precisa passar antes do PR.
- Testes com janela real (Swing/AWT, como o do preview recolhido) são pulados sem tela.
  No Linux sem tela, rode `xvfb-run -a ./gradlew test`; o CI já roda assim.

### Estilo (ktlint)

- As regras ficam no `.editorconfig` (estilo IntelliJ, linhas de até 150
  caracteres, chamadas compactas numa linha só são aceitas).
- `./gradlew ktlintFormat` corrige o que dá sozinho; `./gradlew ktlintCheck`
  confere. O CI roda o `ktlintCheck` em todo PR.

### Checklist do PR

- [ ] Branch `feature/<nome>` a partir da `develop`, PR para a `develop`.
- [ ] Testes novos ou atualizados, `./gradlew test` e `./gradlew ktlintCheck` verdes.
- [ ] KDoc nas APIs públicas novas.
- [ ] Sem estilo solto nas telas; responsivo em janela pequena.
- [ ] Docs e canvas de design atualizados quando o comportamento muda.
- [ ] Revisão de código limpa e CI verde antes do merge.

## Automação (`.github/workflows`)

- `gitflow.yml`: a cada push na `main`, cria a tag (release ou hotfix) e faz o
  merge back para a `develop`.
- `instaladores.yml`: gera os instaladores de Windows, Linux e macOS, e publica
  a Release quando há uma tag `vX.Y.Z`. Também publica a versão de teste
  `pr-<número>` em cada PR.
- `ci.yml`: roda os testes em PRs e na `main`.
