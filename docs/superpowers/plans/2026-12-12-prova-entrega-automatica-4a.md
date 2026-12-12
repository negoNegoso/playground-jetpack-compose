# Etapa 4a: prova única com entrega automática — plano

> **Para executores:** seguir task por task, com TDD (teste vermelho antes do código). Desenho: `docs/superpowers/specs/2026-12-12-prova-entrega-automatica-design.md`. Regras: Linear, "Regras de negócio: prova com entrega automática (etapa 4)". Quando o desenho e as regras divergirem, valem as regras.

**Goal:** o professor inicia uma prova única para a turma; os alunos recebem o enunciado e o tempo; no fim a entrega chega sozinha ao professor, com comprovante.

**Architecture:** lógica pura em `classroom/protocol` (relógio, código de comprovante, nome de pasta); protocolo v4; `ExamRegistry` e `ExamDeliveryStore` no professor; cliente do aluno com entrega pendente em disco; UI em componentes próprios.

**Global Constraints**
- Protocolo `VERSION = 4`. Mensagens de versão antiga são recusadas com a oferta de atualização (como na etapa 2).
- Falha de rede, disco ou mensagem nunca trava nem fecha o playground nem o professor (`runCatching` em cada borda).
- Limites da entrega: os de `AssignmentRules` (50 arquivos, 500 mil caracteres, só texto).
- Relógio: o aluno nunca usa o relógio absoluto dele; calcula com `serverNowMillis` recebido mais o tempo local decorrido.
- Cada linha da conexão tem até `MAX_MESSAGE_CHARS`; a entrega cabe com folga.
- Pastas de entregas e de provas: nomes seguros (sem caminhos fora da pasta da prova).

## Review Focus
1. Aluno com relógio atrasado ou adiantado: o tempo mostrado segue o professor.
2. Reconexão durante a prova: volta com o tempo certo e sem duplicar a entrega.
3. Entrega duplicada (reenvio): o professor grava uma só vez, pelo código.
4. Computador com o mesmo nome em duas máquinas: subpasta com sufixo, sem apagar a primeira.
5. Disco cheio ou pasta sem permissão no professor: o aviso aparece, o app não fecha, e o aluno guarda pendente.

## Task 1: Relógio, comprovante e nome de pasta (puro)

**Files:**
- Create: `classroom/src/main/kotlin/dev/playground/classroom/protocol/ExamRules.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/protocol/ExamRulesTest.kt`

**Interfaces**
- Produces: `object ExamClock { fun remainingMillis(endsAtMillis: Long?, serverNowMillis: Long, localElapsedMillis: Long): Long? }` (null = sem horário); `object ReceiptCode { fun of(files: Map<String, String>): String }` (6 caracteres A-Z2-9 sem O/0/I/1); `object FolderNames { fun uniqueFolder(existing: Set<String>, computer: String): String }` (`PC-01`, `PC-01-2`, `PC-01-3`, case-insensitive).

- [ ] **Passo 1:** testes: restante com `endsAt` (300 s, decorrido 100 s → 200 s); restante negativo vira 0; `endsAt` nulo → null; código tem 6 caracteres, é estável para o mesmo conteúdo e muda com o conteúdo; sufixo `-2`, `-3` sem diferenciar maiúsculas.
- [ ] **Passo 2:** rodar `./gradlew :classroom:test --tests '*ExamRulesTest*'` e ver falhar.
- [ ] **Passo 3:** implementar as três funções.
- [ ] **Passo 4:** rodar de novo, verde.

## Task 2: Protocolo v4 (mensagens e limite)

**Files:**
- Modify: `classroom/src/main/kotlin/dev/playground/classroom/protocol/Messages.kt`, `ClassroomProtocol.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/protocol/ExamMessagesTest.kt`

**Interfaces**
- Produces: `data class ExamInfo(val id: String, val title: String, val files: Map<String, String>, val endsAtMillis: Long?, val serverNowMillis: Long)`; `TeacherMessage.ExamStarted(exam: ExamInfo)`, `TeacherMessage.ExamExtended(examId: String, endsAtMillis: Long, serverNowMillis: Long)`, `TeacherMessage.ExamEnded(examId: String, serverNowMillis: Long)`, `TeacherMessage.ExamReceipt(examId: String, receivedAtMillis: Long, fileCount: Int, code: String, droppedFiles: Int, lateByNetwork: Boolean)`; `StudentMessage.ExamSubmission(examId: String, files: Map<String, String>, submittedAtMillis: Long, lateByNetwork: Boolean)`.
- Mudanças: `VERSION = 4`.

- [ ] **Passo 1:** teste de ida e volta JSON para cada mensagem nova; teste de que `ExamSubmission` com conteúdo perto de 500 mil caracteres cabe em `MAX_MESSAGE_CHARS`.
- [ ] **Passo 2:** ver falhar. **Passo 3:** implementar. **Passo 4:** verde, e rodar `./gradlew :classroom:test`.

## Task 3: Prova no professor (`ExamRegistry`)

**Files:**
- Create: `classroom/src/main/kotlin/dev/playground/classroom/teacher/ExamRegistry.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/teacher/ExamRegistryTest.kt`

**Interfaces**
- Produces: `class ExamRegistry(clock: () -> Long)` com `val current: StateFlow<ExamRun?>`, `start(title, files, durationMinutes: Int?)`, `extend(minutes)`, `end()`, `isInExam(computerId)`, `recordSubmission(computerId, submission): ReceiptResult`. `ExamRun(id, title, files, endsAtMillis, startedAtMillis, submissions)`. `durationMinutes` aceita 5..360 ou null (sem horário).

- [ ] **Passo 1:** testes: iniciar com 10 min deixa `endsAt = now + 600_000`; prorrogar 5 soma; encerrar define o fim agora; com horário, `tick` no fim encerra sozinho; sem horário, só encerra com `end()`; entrega antes do fim é aceita; entrega depois do fim sem `lateByNetwork` é recusada; com `lateByNetwork` é aceita e marcada.
- [ ] **Passo 2:** ver falhar. **Passo 3:** implementar. **Passo 4:** verde.

## Task 4: Gravação das entregas (`ExamDeliveryStore`)

**Files:**
- Create: `classroom/src/main/kotlin/dev/playground/classroom/teacher/ExamDeliveryStore.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/teacher/ExamDeliveryStoreTest.kt`

**Interfaces**
- Produces: `class ExamDeliveryStore(root: Path)` com `fun save(examTitle: String, examId: String, computer: String, submission: ExamSubmission, receipt: ExamReceipt): Result<Path>`. Pasta: `root/<título seguro>-<examId curto>/<computador>/`, com `entrega.json` (horário, código, lateByNetwork, lista) e os arquivos. Computador repetido recebe sufixo (`FolderNames`). Mesma entrega (mesmo código) não grava de novo.

- [ ] **Passo 1:** testes com diretório temporário: grava arquivos e `entrega.json`; caminho de arquivo com `..` é recusado; segundo computador com o mesmo nome vai para `-2`; reenvio com o mesmo código não duplica; falha de escrita devolve `Result.failure`, sem lançar.
- [ ] **Passo 2:** ver falhar. **Passo 3:** implementar usando `AssignmentRules` para os caminhos. **Passo 4:** verde.

## Task 5: Servidor do professor (ligar prova, entregas e comprovante)

**Files:**
- Modify: `classroom/src/main/kotlin/dev/playground/classroom/teacher/ClassroomServer.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/teacher/ExamServerTest.kt` (loopback, como `ServerResilienceTest`)

**Interfaces**
- Consumes: `ExamRegistry`, `ExamDeliveryStore`, mensagens da Task 2.
- Produces: ao conectar com prova rodando, o aluno recebe `ExamStarted`; `ExamExtended` e `ExamEnded` vão para todos os conectados; `ExamSubmission` gera `ExamReceipt` (mesmo se duplicada).

- [ ] **Passo 1:** testes loopback: aluno conectado recebe `ExamStarted`; entrega chega ao disco e volta comprovante com o mesmo código; reenvio não grava de novo; mensagem de aluno que não está na prova é recusada sem derrubar a sessão.
- [ ] **Passo 2:** ver falhar. **Passo 3:** implementar. **Passo 4:** verde.

## Task 6: Cliente do aluno (relógio, entrega automática, pendência)

**Files:**
- Modify: `classroom/src/main/kotlin/dev/playground/classroom/student/ClassroomClient.kt`
- Create: `classroom/src/main/kotlin/dev/playground/classroom/student/PendingDelivery.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/student/ExamClientTest.kt`

**Interfaces**
- Produces: `ClassroomClient.exam: StateFlow<ExamView?>` com `ExamView(info, remainingMillis, receipt: ExamReceipt?, state: Running|Ended)`; `fun submitNow()`; no fim, envia `ExamSubmission` a partir da cópia da pasta da prova; `PendingDelivery` grava `pending-<examId>.json` e reenvia em cada conexão até o `ExamReceipt`.

- [ ] **Passo 1:** testes: `remainingMillis` segue o professor mesmo com relógio local deslocado; após o fim, envia a entrega uma vez; sem conexão no fim, grava pendente e reenvia ao reconectar; o comprovante limpa a pendência.
- [ ] **Passo 2:** ver falhar. **Passo 3:** implementar. **Passo 4:** verde.

## Task 7: Telas (professor e aluno) com componentes

**Files:**
- Create: `teacher/src/main/kotlin/dev/playground/teacher/ui/components/ExamBar.kt`, `ui/ExamStartDialog.kt`, `ui/components/ExamReceiptCard.kt` (aluno em `app/.../ui/components/`)
- Create: `teacher/src/main/kotlin/dev/playground/teacher/presentation/ExamUiState.kt`, `app/.../presentation/ExamUiState.kt`
- Modify: `teacher/.../ui/TeacherScreen.kt`, `app/.../ui/PlaygroundScreen.kt`
- Test: `teacher/src/test/.../ExamUiStateTest.kt`, `app/src/test/.../ExamUiStateTest.kt`

**Interfaces**
- Produces: `ExamBarUiState(title, timeText, submittedCount, totalCount, endsButtonText)` (mapper puro); `ExamReceiptUiState(text)` com "Entregue às HH:MM · código XXXXXX".

- [ ] **Passo 1:** testes de mapeamento: com horário mostra "Faltam 04:32"; sem horário mostra "Tempo de prova 12:10 · termina quando o professor encerrar"; comprovante com horário e código.
- [ ] **Passo 2:** ver falhar. **Passo 3:** implementar mapeadores e componentes sem estado. **Passo 4:** verde. **Passo 5:** capturas em janela grande e pequena (como na etapa 3), e checar rótulos para leitor de tela.

## Task 8: Revisão final, CI e entrega

- [ ] Rodar `./gradlew :app:test :teacher:test :classroom:test :updater:test :engine:test` e ver tudo verde.
- [ ] Revisão do branch inteiro até não apontar nada; corrigir só o que for Crítico ou Importante, com teste vermelho antes.
- [ ] Commit e push no branch de desenvolvimento, PR para `main` com corpo em pt-BR, e pedir o "pode" do Yuri para o merge.
