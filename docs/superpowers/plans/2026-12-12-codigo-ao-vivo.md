# Código ao vivo (etapa 3) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** O professor vê, com poucos segundos de atraso, o código, os problemas e uma foto do preview de cada aluno: miniatura no card e uma tela do aluno ao clicar.

**Architecture:** O aluno publica três coisas pelo `ClassroomClient` (código do projeto aberto, foto do preview, "parou"), só enquanto conectado e com "Professor acompanhando" ligado. A foto vem de uma `GraphicsLayer` dentro da composição isolada do preview. O professor guarda o último estado por computador num registro em memória (`LiveWorkRegistry`) e a UI lê dele.

**Tech Stack:** Kotlin 2.5, Compose Multiplatform 1.13 (GraphicsLayer), kotlinx-serialization, coroutines, javax.imageio (PNG), kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-12-codigo-ao-vivo-design.md`

## Global Constraints

- Envio só com o aviso "Professor acompanhando" ligado; desligado → `LiveStopped` e nada mais é enviado.
- Só os arquivos `.kt` do projeto da aba ativa (`WorkspaceSnapshot.projectSources(activeTab)`).
- Limites do código: 50 arquivos e 500 mil caracteres (`AssignmentRules.MAX_FILES`, `MAX_TOTAL_CHARS`); acima disso, só o arquivo ativo (cortado em 500 mil).
- Código: debounce de 2 s, só se mudou. Foto: a cada 3 s, só se os bytes mudaram, até 640 px de largura, PNG.
- Foto decodificada no professor: no máximo 2 MB e 2000×2000 px; inválida é descartada.
- `ClassroomProtocol.VERSION = 3`.
- Regra do professor: nenhuma falha de captura, rede ou envio pode travar ou fechar o playground do aluno (nem o app do professor). Exceções nunca escapam para escopos do Compose.
- Protocolo num sentido só para o ao vivo (aluno → professor).
- Textos da UI em português; componentes pequenos e interfaces de ações (padrão das etapas 1 e 2).

## Review Focus

- Aviso desligado no meio do envio: nenhuma mensagem `CodeChanged`/`PreviewFrame` sai depois de `LiveStopped` (teste na Task 3).
- Foto malformada ou gigante vinda de uma máquina qualquer: o professor descarta sem exceção (teste na Task 2).
- Aluno com erro de compilação: a última foto continua no professor, marcada como antiga (teste na Task 6).
- Captura que lança (preview quebrado, janela minimizada): o playground segue e só a foto deixa de ir (teste na Task 5).
- 40 alunos mandando foto: decodificação no professor não roda na thread da tela e é feita uma vez por foto (teste na Task 6).

---

### Task 1: Mensagens do protocolo v3

**Files:**
- Modify: `classroom/src/main/kotlin/dev/playground/classroom/protocol/Messages.kt`, `ClassroomProtocol.kt`
- Create: `classroom/src/main/kotlin/dev/playground/classroom/protocol/LiveCodeRules.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/LiveCodeRulesTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable enum class DiagnosticSeverity { Error, Warning, Info }`
  - `@Serializable data class LiveDiagnostic(val severity: DiagnosticSeverity, val message: String, val file: String? = null, val line: Int? = null, val column: Int? = null)`
  - `@Serializable data class LiveCode(val project: String?, val activeFile: String?, val files: Map<String, String>, val diagnostics: List<LiveDiagnostic>)`
  - `StudentMessage.CodeChanged(val code: LiveCode)` (`@SerialName("code")`), `StudentMessage.PreviewFrame(val png: String /* base64 */, val width: Int, val height: Int)` (`"frame"`), `StudentMessage.LiveStopped` (`"live-stopped"`)
  - `object LiveCodeRules { fun fit(code: LiveCode): LiveCode }` (aplica os limites; no máximo 200 problemas, mensagem cortada em 500 caracteres)

- [ ] **Step 1: Testes** `LiveCodeRulesTest`:
  - `projeto dentro dos limites passa inteiro`: 2 arquivos → `fit(code) == code`.
  - `projeto grande demais manda so o arquivo ativo`: 60 arquivos, `activeFile = "Main.kt"` → `files.keys == setOf("Main.kt")`.
  - `arquivo ativo gigante e cortado`: um arquivo de 600_000 chars → `files["Main.kt"]!!.length == 500_000`.
  - `problemas sao limitados`: 300 diagnósticos de 1000 chars → 200 itens, cada `message.length == 500`.
  - `mensagens novas fazem ida e volta no JSON`: `CodeChanged`, `PreviewFrame`, `LiveStopped` encode/decode com `ClassroomProtocol.json` iguais.
- [ ] **Step 2:** `./gradlew :classroom:test --tests '*LiveCodeRulesTest*'` → falha (não compila).
- [ ] **Step 3:** Implementar as classes acima e `VERSION = 3`. Nos pontos que fazem `when` em `StudentMessage` (`ClassroomServer.handle`), por ora ignorar as três novas (`-> Unit`).
- [ ] **Step 4:** `./gradlew :classroom:test` → tudo passa.
- [ ] **Step 5:** Commit "Protocolo v3: mensagens de código ao vivo".

### Task 2: Registro do professor e recebimento no servidor

**Files:**
- Create: `classroom/src/main/kotlin/dev/playground/classroom/teacher/LiveWorkRegistry.kt`
- Modify: `classroom/src/main/kotlin/dev/playground/classroom/teacher/ClassroomServer.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/LiveWorkTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces:
  - `data class PreviewImage(val png: ByteArray, val width: Int, val height: Int, val receivedAtMillis: Long)` (equals/hashCode por conteúdo)
  - `data class LiveWork(val code: LiveCode? = null, val frame: PreviewImage? = null, val codeAtMillis: Long? = null, val isStopped: Boolean = false)`
  - `class LiveWorkRegistry(clock: () -> Long = System::currentTimeMillis)`: `val work: StateFlow<Map<String, LiveWork>>`, `fun codeChanged(id: String, code: LiveCode)`, `fun frameReceived(id: String, png: ByteArray, width: Int, height: Int)`, `fun stopped(id: String)`, `fun forget(id: String)`
  - `ClassroomServer(..., val liveWork: LiveWorkRegistry = LiveWorkRegistry())`; `registry.dismiss` → também `liveWork.forget`.
  - `object PreviewFrames { fun decode(base64: String): ByteArray? }` em `LiveWorkRegistry.kt`: null se base64 inválido, > 2 MB, não for PNG (assinatura) ou se `width/height` fora de 1..2000.

- [ ] **Step 1: Testes** `LiveWorkTest`:
  - `codigo e foto chegam ao registro`: aluno real (`ClassroomClient` não; socket cru como em `ServerResilienceTest`) manda Hello + `CodeChanged` + `PreviewFrame` (PNG 2×2 gerado com ImageIO) → `server.liveWork.work.value["PC-1"]` tem `code` e `frame.width == 2`.
  - `foto invalida e descartada sem derrubar`: `PreviewFrame("não é base64", 10, 10)` e um PNG com `width = 5000` → `frame == null`, aluno continua online, nenhuma exceção no escopo pai.
  - `live stopped limpa codigo e foto`: depois de `LiveStopped` → `code == null`, `frame == null`, `isStopped`.
  - `codigo novo reabre depois de parar`: `codeChanged` após `stopped` → `isStopped == false`.
- [ ] **Step 2:** rodar → falha.
- [ ] **Step 3:** Implementar; o servidor aplica `LiveCodeRules.fit` ao receber (não confia no aluno) e decodifica a foto já no thread de leitura da sessão (IO).
- [ ] **Step 4:** `./gradlew :classroom:test` → passa.
- [ ] **Step 5:** Commit.

### Task 3: Publicação no aluno (`ClassroomClient`)

**Files:**
- Modify: `classroom/src/main/kotlin/dev/playground/classroom/student/ClassroomClient.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/LivePublishTest.kt`

**Interfaces:**
- Consumes: Tasks 1–2.
- Produces no `ClassroomClient`:
  - `fun publishCode(code: LiveCode?)` (null = nada para mostrar; guarda o último)
  - `fun publishFrame(png: ByteArray, width: Int, height: Int)` (ignora se os bytes forem iguais ao último)
  - `val isLiveSharing: StateFlow<Boolean>` = conectado e `settings.showMonitoringNotice`
- Regras: dentro de `runSession`, um coletor envia `CodeChanged(LiveCodeRules.fit(code))` e `PreviewFrame` só enquanto `isLiveSharing`; quando passa de true → false envia `LiveStopped` uma vez; ao (re)conectar com aviso ligado, reenvia o último código e a última foto.

- [ ] **Step 1: Testes** `LivePublishTest` (servidor + cliente reais em localhost, como `ClassroomConnectionTest`):
  - `codigo e foto chegam com o aviso ligado`.
  - `aviso desligado manda live stopped e nada depois`: `server.updateSettings(ClassroomSettings(false))`, depois `publishCode(...)`/`publishFrame(...)` → registro `isStopped` e `code == null` após 1 s.
  - `religar o aviso reenvia o ultimo estado`.
  - `reconectar reenvia o ultimo codigo`: parar e subir outro servidor; `liveWork` do novo tem o código.
- [ ] **Step 2:** rodar → falha.
- [ ] **Step 3:** Implementar (StateFlows `latestCode`/`latestFrame`; envio dentro de `senders`, já protegido pelo handler do escopo).
- [ ] **Step 4:** `./gradlew :classroom:test` → passa.
- [ ] **Step 5:** Commit.

### Task 4: Código do projeto aberto no playground

**Files:**
- Create: `app/src/main/kotlin/dev/playground/app/classroom/LiveCodeMapper.kt`
- Modify: `app/src/main/kotlin/dev/playground/app/classroom/ClassroomController.kt`, `app/src/main/kotlin/dev/playground/app/Main.kt`
- Test: `app/src/test/kotlin/dev/playground/app/classroom/LiveCodeMapperTest.kt`, `ClassroomControllerTest.kt`

**Interfaces:**
- Consumes: Task 3 (`publishCode`, `isLiveSharing`).
- Produces:
  - `object LiveCodeMapper { fun from(snapshot: WorkspaceSnapshot, state: PlaygroundUiState): LiveCode? }`: null sem aba ativa; `files = snapshot.projectSources(activeTab)` (caminhos relativos ao projeto), `activeFile` relativo ao projeto, diagnósticos de `state.compilation.diagnostics` (`Severity` do engine → `DiagnosticSeverity`, `file` relativo ao projeto).
  - `ClassroomController.create(..., workspace: StateFlow<WorkspaceSnapshot>, ...)`: combina com `playgroundState`, `distinctUntilChanged`, `debounce(2_000)`, `client.publishCode`. Tudo em `runCatching`.
  - `val isLiveSharing: StateFlow<Boolean>` repassado pelo controller.

- [ ] **Step 1: Testes** `LiveCodeMapperTest`: sem aba → null; aba `aula/telas/Home.kt` com `aula/Main.kt` → `files.keys == setOf("Main.kt", "telas/Home.kt")`, `activeFile == "telas/Home.kt"`, `project == "aula"`; diagnóstico `ERROR` em `telas/Home.kt` linha 3 vira `LiveDiagnostic(Error, ..., "telas/Home.kt", 3)`.
- [ ] **Step 2:** rodar → falha.
- [ ] **Step 3:** Implementar; `Main.kt` passa `workspace.snapshot`.
- [ ] **Step 4:** `./gradlew :app:test` → passa.
- [ ] **Step 5:** Commit.

### Task 5: Foto do preview no aluno

**Files:**
- Create: `app/src/main/kotlin/dev/playground/app/classroom/PreviewFrameEncoder.kt`, `app/src/main/kotlin/dev/playground/app/ui/components/PreviewCapture.kt`
- Modify: `IsolatedPreviewHost.kt`, `PreviewPane.kt`, `PlaygroundScreen.kt`, `ClassroomController.kt`, `Main.kt`
- Test: `app/src/test/kotlin/dev/playground/app/classroom/PreviewFrameEncoderTest.kt`, `ClassroomControllerTest.kt`

**Interfaces:**
- Consumes: Task 3 (`publishFrame`), Task 4 (`isLiveSharing`).
- Produces:
  - `object PreviewFrameEncoder { fun encode(image: BufferedImage, maxWidth: Int = 640): EncodedFrame? }`, `data class EncodedFrame(val png: ByteArray, val width: Int, val height: Int)`; reduz mantendo proporção, nunca aumenta; null para imagem 0×0.
  - `class PreviewCapture { suspend fun capture(): ImageBitmap? }`: o host registra a `GraphicsLayer` (`rememberGraphicsLayer()` + `Modifier.drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }` dentro do `setContent` do `ComposePanel`); sem preview pronto → null. `IsolatedPreviewHost(..., capture: PreviewCapture? = null)`.
  - No `ClassroomController`: `fun attachPreviewCapture(capture: PreviewCapture)`; um laço a cada 3 s, só com `isLiveSharing`, captura na thread da UI (`withContext(Dispatchers.Main)`), codifica em `Dispatchers.Default`, chama `client.publishFrame`. Qualquer exceção é engolida.

- [ ] **Step 1: Testes**:
  - `PreviewFrameEncoderTest`: 1280×720 → 640×360 e os bytes começam com a assinatura PNG; 300×200 continua 300×200; 0×0 → null.
  - `ClassroomControllerTest`: `captura que lanca nao derruba o playground`: `PreviewCapture` falsa que lança → o escopo pai segue ativo e nenhum frame é publicado (usar escopo com handler que registra exceções, como `ServerResilienceTest`).
- [ ] **Step 2:** rodar → falha.
- [ ] **Step 3:** Implementar. `PreviewCapture` é uma interface (`fun interface PreviewCapture { suspend fun capture(): ImageBitmap? }`) com a implementação `GraphicsLayerPreviewCapture` no componente, para o teste poder trocar.
- [ ] **Step 4:** `./gradlew :app:test` → passa. Conferência visual com Xvfb: playground real + servidor de teste; o registro recebe uma foto não vazia (descartar o script depois).
- [ ] **Step 5:** Commit.

### Task 6: Miniatura no card e tela do aluno no professor

**Files:**
- Create: `teacher/src/main/kotlin/dev/playground/teacher/presentation/StudentDetailUiState.kt`, `teacher/src/main/kotlin/dev/playground/teacher/presentation/PreviewImageCache.kt`, `teacher/src/main/kotlin/dev/playground/teacher/ui/StudentDetailScreen.kt`, `teacher/src/main/kotlin/dev/playground/teacher/ui/components/CodeViewer.kt`, `ProblemsList.kt`, `PreviewThumbnail.kt`
- Modify: `TeacherUiState.kt`, `StudentCardMapper.kt`, `TeacherViewModel.kt`, `TeacherScreen.kt`, `TeacherActions.kt`, `StudentCard.kt`, `teacher/Main.kt`, `README.md`
- Test: `teacher/src/test/kotlin/dev/playground/teacher/StudentCardMapperTest.kt`, `teacher/src/test/kotlin/dev/playground/teacher/PreviewImageCacheTest.kt`

**Interfaces:**
- Consumes: Task 2 (`LiveWorkRegistry.work`, `PreviewImage`).
- Produces:
  - `StudentCardUiState` ganha `thumbnail: ImageBitmap?`, `liveText: String?` ("Acompanhamento desligado", "Último preview que funcionou", "Atualizado há 5 s" etc.).
  - `class PreviewImageCache { fun bitmapOf(image: PreviewImage): ImageBitmap? }`: decodifica uma vez por `PreviewImage` (identidade), guarda só a última de cada aluno; chamado no `combine` que já roda fora da thread da tela (`flowOn(Dispatchers.Default)`).
  - `StudentCardMapper.map(presence, latestVersion, live: LiveWork?, bitmap: ImageBitmap?)`; foto marcada "último preview que funcionou" quando `presence.status.compile` não é `Success`.
  - `data class StudentDetailUiState(val card: StudentCardUiState, val files: List<String>, val activeFile: String?, val code: Map<String, String>, val problems: List<ProblemUiState>, val preview: ImageBitmap?, val previewText: String?)`, `data class ProblemUiState(val text: String, val location: String?, val isError: Boolean)`.
  - `TeacherUiState.detail: StudentDetailUiState?`; `TeacherViewModel.openStudent(id: String)`, `closeStudent()`; `TeacherActions.onOpenStudent(id)`, `onCloseStudent()`; card clicável.

- [ ] **Step 1: Testes**:
  - `StudentCardMapperTest`: `aviso desligado mostra texto no lugar da miniatura` (`LiveWork(isStopped = true)` → `thumbnail == null`, `liveText == "Acompanhamento desligado"`); `aluno com erro mantem a ultima foto` (status `Errors` + frame → `thumbnail != null`, `liveText == "Último preview que funcionou"`).
  - `PreviewImageCacheTest`: `decodifica uma vez por foto` (mesmo `PreviewImage` duas vezes → mesma instância de `ImageBitmap`); `png invalido vira null`.
- [ ] **Step 2:** rodar → falha.
- [ ] **Step 3:** Implementar UI: `StudentDetailScreen(state, onBack)` com `CodeViewer` (abas, texto monoespaçado só leitura, rolagem), `ProblemsList`, `PreviewThumbnail` (mantém proporção). `TeacherScreen` mostra a tela do aluno no lugar da grade quando `state.detail != null`. README: seção do Playground Professor ganha "Código ao vivo".
- [ ] **Step 4:** `./gradlew :teacher:test :app:test :classroom:test` → passa. Conferência visual com Xvfb (alunos falsos com código e foto; screenshots da grade e da tela do aluno em `/mnt/project-files/monitoramento-turma/`).
- [ ] **Step 5:** Commit.

### Task 7: Revisão, PR e versão de teste

- [ ] Code review do branch inteiro (superpowers:requesting-code-review) e correções até ficar limpo.
- [ ] `./gradlew :teacher:test :app:test :classroom:test :updater:test :engine:test` → tudo passa.
- [ ] Abrir PR "Etapa 3: código ao vivo", acompanhar CI e a versão de teste; merge só com o "pode" do Yuri.
