# Várias provas por aluno ao mesmo tempo — plano

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** o mesmo computador faz 1 ou N provas abertas ao mesmo tempo, cada uma independente.

**Architecture:** o professor passa a registrar computador → conjunto de provas (`ExamRegistry`);
o aluno passa a guardar uma lista de provas (`ExamTracker.views`) e o controlador do app expõe a
prova escolhida para a faixa e o painel, com um seletor novo (`ExamSwitcher`) no `designsystem`.

**Tech Stack:** Kotlin, Compose Multiplatform desktop, kotlinx.serialization, coroutines, JUnit.

**Spec:** `docs/superpowers/specs/2026-12-17-varias-provas-por-aluno-design.md`

## Global Constraints
- `ClassroomProtocol.VERSION = 7`; release `v3.0.0`.
- Textos: "Todos os conectados"; linha do computador já em prova: "Também em: <títulos>".
- Tempo curto da aba: "42:17" (mm:ss), "1:12:05" (h:mm:ss a partir de 1 h), "Sem horário",
  "Encerrada" (encerrada sem comprovante), "Entregue" (com comprovante).
- Prova nova não muda a prova escolhida; a primeira prova recebida é escolhida sozinha.
- KDoc em toda API pública nova; nada de estilo solto nas telas; responsivo em 360/720/1280.

## Review Focus
1. Duas provas abertas, o aluno digita na dissertativa de A, troca para B antes de 500 ms: o
   texto de A precisa ser gravado em A (nunca em B) e entrar na entrega de A. → teste na Tarefa 4.
2. Prova A encerra enquanto B está escolhida: entrega automática de A sai com as pastas de A. → Tarefa 2 (cliente) e Tarefa 4.
3. Reconexão no meio de duas provas: o aluno recebe as duas de novo, sem duplicar abas. → Tarefas 1 e 2.
4. Clique duplo em "Aplicar" (mesma prova duas vezes para o mesmo alvo): o aluno fica numa só. → Tarefa 1.
5. Queda de rede e fim local de A com B ainda aberta: só A vira pendente atrasada. → Tarefa 2.

---

### Tarefa 1: Professor — computador em várias provas
**Files:** Modify `classroom/.../teacher/ExamRegistry.kt`, `classroom/.../teacher/ClassroomServer.kt`,
`classroom/.../protocol/ClassroomProtocol.kt`. Test: `classroom/src/test/.../teacher/ExamRegistryVariasProvasTest.kt`, `ExamServerTest.kt`.

**Interfaces (produz):**
- `ExamRegistry.claim(computer: String, semesterId: String?): List<ExamRun>` — provas abertas do alvo em que o computador ainda não está (pula prova cujo título ele já tem aberta).
- `ExamRegistry.openRunsOf(computer: String): List<ExamRun>` — provas não encerradas do computador.
- `ExamRegistry.runsOf(computer: String): List<ExamRun>` — todas as provas da sessão do computador.
- `ExamRegistry.inExam: StateFlow<Map<String, List<String>>>` (computador → títulos das provas abertas), substitui `busy`.
- Remove `assignedRun` e `busy`.
- `ClassroomProtocol.VERSION = 7`.

- [ ] Reescrever os testes de `ExamRegistryVariasProvasTest`: `computadorFazDuasProvasAoMesmoTempo` (AllFree A e Semester B → `claim` devolve as duas, `openRunsOf` tem 2), `mesmaProvaDuasVezesNaoDuplica` (duas `start` com mesmo título AllFree → computador fica em 1), `computadoresTiraQuemJaTemProvaDeMesmoTitulo` (e recusa se vazio), `computadoresAceitaQuemEstaEmOutraProva`, `entregaDeProvaEmQueNaoEstaEhRecusada`, `inExamListaTitulosAbertos`, `encerradaSaiDeInExam`.
- [ ] Rodar `./gradlew :classroom:test --tests '*ExamRegistryVariasProvas*'` → falha.
- [ ] Implementar: `assigned: MutableMap<String, MutableSet<String>>`; `recordSubmission` aceita se o id está no conjunto do computador (ou o alvo combina, como hoje).
- [ ] Servidor: no Hello e em `chooseSemester`, `claim(...)` + reenviar `openRunsOf` (sem duplicar as recém-reivindicadas) → `examLines` de cada; para cada prova de `runsOf` encerrada sem entrega no prazo do computador, `ExamEnded`. `start` envia a prova a cada sessão cujo `claim` inclui o id dela. `changeSemester` recusa se `openRunsOf` não está vazio.
- [ ] Teste de servidor `alunoRecebeDuasProvasEReconectaComAsDuas` em `ExamServerTest` (cliente de teste conta `ExamStarted` por id).
- [ ] Rodar `./gradlew :classroom:test` → passa. Commit.

### Tarefa 2: Aluno — rastreador e cliente com várias provas
**Files:** Modify `classroom/.../student/ExamTracker.kt`, `classroom/.../student/ClassroomClient.kt`. Test: `ExamTrackerTest.kt`, `ExamClientTest.kt`.

**Interfaces (produz):**
- `ExamTracker.views: StateFlow<List<ExamView>>` (ordem de início); `ExamView.imagesRequestedAtMillis: Long`.
- `ExamTracker.remainingMillis(examId)`, `elapsedMillis(examId)`, `lateForEnd(examId)`, `imageTimedOut(examId)` (prazo pela própria prova).
- `started(info)`: mesma id → atualiza no lugar (mantém comprovante e imagens prontas); id nova → remove as encerradas com comprovante e acrescenta no fim.
- `ClassroomClient.exams: StateFlow<List<ExamView>>`, `remainingMillisOrNull(examId)`, `elapsedMillisOrNull(examId)`, `submitNow(examId)`.

- [ ] Testes no `ExamTrackerTest`: `duasProvasConvivem`, `mensagemDeUmaNaoMexeNaOutra` (extended/ended/receipt/image), `encerradaEntregueSaiQuandoOutraComeca`, `reconexaoDaMesmaProvaNaoDuplica`, `prazoDasImagensEhPorProva`.
- [ ] Testes no `ExamClientTest`: `fimDeUmaEntregaSoEla` (A termina, B segue; entrega de A com arquivos de A), `fimLocalSemRedeSoDaProvaQueAcabou`.
- [ ] Rodar → falha; implementar; laço de 1 s percorre todas as provas (`checkOfflineEnd` e `imageTimedOut` por prova); `markDisconnected` marca todas.
- [ ] `./gradlew :classroom:test` → passa. Commit.

### Tarefa 3: `ExamSwitcher` no designsystem
**Files:** Create `designsystem/.../components/ExamSwitcher.kt`, `ExamSwitcherUiState.kt`. Test: `designsystem/src/test/.../components/ExamSwitcherTest.kt`. Doc: `designsystem/README.md`.

**Interfaces (produz):**
- `data class ExamTabUiState(val id: String, val title: String, val timeText: String, val isNew: Boolean)`
- `data class ExamSwitcherUiState(val exams: List<ExamTabUiState>, val selectedId: String)`
- `@Composable fun ExamSwitcher(state: ExamSwitcherUiState, onSelect: (String) -> Unit, modifier: Modifier = Modifier)` — linha rolável na horizontal (`Row` + `horizontalScroll`), uma aba por prova (chip com título, tempo e ponto de nova com `contentDescription` "nova"), aba escolhida com `selected` semântico; alvo mínimo 36 dp de altura.
- [ ] Teste de UI: mostra títulos e tempos; clique chama `onSelect(id)`; aba escolhida marcada `isSelected`; em 360 dp com 3 abas, a linha não quebra (altura de uma aba).
- [ ] Rodar `./gradlew :designsystem:test --tests '*ExamSwitcher*'` → falha; implementar; passa. Commit.

### Tarefa 4: App do aluno — prova escolhida, faixa e painel
**Files:** Modify `app/.../classroom/ClassroomController.kt`, `ExamBandMapper.kt` (+ `ExamTabMapper` no mesmo arquivo), `app/.../presentation/ExamPanelViewModel.kt`, `ExamPanelUiState.kt`, `app/.../ui/components/exam/ExamPanel.kt`, `app/.../Main.kt`. Tests: `ClassroomControllerTest`, `ExamBandMapperTest`, `ExamPanelViewModelTest`.

**Interfaces:**
- Consome Tarefa 2 e 3.
- `ClassroomController.examTabs: StateFlow<ExamSwitcherUiState?>` (nulo com menos de 2), `selectExam(id: String)`, `exam` (faixa da escolhida), `examView` (escolhida), `examFolders` (pastas da escolhida), `submitNow()` (escolhida).
- `ExamBandMapper.shortTime(view, remainingMillis, elapsedMillis): String` (textos das Global Constraints).
- `ExamPanelViewModel`: sessão por prova (`Map<String, Session>`), gravações pendentes por (prova, questão) com as pastas capturadas; trocar de prova não cancela nem perde texto; `delivery(folders)` usa os rascunhos da prova de `folders`; `flushPendingAnswers()` grava todas.
- `ExamPanelUiState.title: String?` — "Prova · <título>" quando há 2+ provas, senão nulo (cabeçalho "Prova").
- [ ] Testes: `trocarDeProvaAntesDaPausaGravaNaProvaCerta` (Review Focus 1), `entregaDeAUsaRascunhoDeAMesmoComBEscolhida`, `voltarParaAProvaMantemQuestaoAberta`, `provaNovaNaoRoubaEscolha`, `primeiraProvaEscolhidaSozinha`, `escolhidaQueSaiDaListaVaiParaPrimeira`, `abaNovaPerdePontoAoAbrir`, `shortTime` (todos os textos).
- [ ] Implementar; `Main.kt` desenha `ExamSwitcher` acima da `ExamBand` quando `examTabs` não é nulo.
- [ ] `./gradlew :app:test` → passa. Capturas 1280/720/360 com 2 provas. Commit.

### Tarefa 5: Professor — diálogo "Aplicar" e filtro
**Files:** Modify `teacher/.../presentation/ExamComputerMapper.kt`, `TeacherViewModel.kt`, `teacher/.../ui/components/ApplyExamDialog.kt`, `TeacherActions.kt` (KDoc). Tests: testes existentes do mapper/diálogo.
- `ExamComputer.busy` sai; entra `alsoIn: String?` ("Também em: LDDM 2026-2"); linha sempre habilitada.
- "Todos os alunos livres" → "Todos os conectados". Filtro por prova usa `openRunsOf`/`runsOf`.
- [ ] Atualizar testes (texto e habilitado), rodar `./gradlew :teacher:test` → passa. Commit.

### Tarefa 6: Docs, canvas e verificação
- [ ] README/CONTRIBUTING (protocolo v7, várias provas), KDoc revisado.
- [ ] `./gradlew build` (com xvfb-run como o CI) → verde.
- [ ] Atualizar o canvas com as capturas reais (Histórico de entregas). Commit, PR para `develop`.
