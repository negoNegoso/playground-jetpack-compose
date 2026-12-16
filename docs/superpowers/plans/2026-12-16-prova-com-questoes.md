# Prova com questões — plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** prova feita de 1–2 dissertativas + 1–2 práticas, cada questão com enunciado, imagem opcional e projeto opcional; o aluno responde numa tela de prova com abas; o professor confere numa prévia "como o aluno vê"; o playground salva o preview como PNG.

**Architecture:** o modelo e as regras ficam no módulo `classroom` (compartilhado pelos dois apps). O protocolo sobe para v6: `ExamInfo` leva as questões e cada imagem vai numa mensagem `ExamImage` própria. Os componentes visuais da questão vivem no `designsystem` e são usados pela tela do aluno e pela prévia do professor. No aluno, cada questão prática é uma pasta de 1º nível do workspace; as dissertativas são `.md` numa pasta só de respostas.

**Tech Stack:** Kotlin, Compose Multiplatform Desktop, kotlinx.serialization, JUnit + compose ui-test (padrão do repo), Gradle.

**Spec:** `docs/superpowers/specs/2026-12-16-prova-com-questoes-design.md` (ler junto). Telas: canvas "Playground: fluxos e telas", pranchetas `Professor-4*`, `Aluno-10*`.

## Global Constraints

- Composição: 1–2 `Essay` **e** 1–2 `Practical`; enunciado não vazio, até 10 000 caracteres.
- Enunciados + projetos da prova inteira: até 300 000 caracteres.
- Imagem: PNG ou JPEG pelos bytes (não pela extensão), até 500 KB (512 000 bytes), até 4096 px de lado.
- Resposta dissertativa: até 20 000 caracteres por questão; gravada ~500 ms depois da última mudança.
- `ClassroomProtocol.VERSION` 5 → 6. Release final **v2.0.0**.
- Falha nunca bloqueia o app do aluno; imagem que falhar mostra "A imagem não chegou. Avise o professor."
- Modo prova sempre ligado: a caixa de resposta usa o mesmo bloqueio de colar de fora do editor.
- `designsystem` não depende de `app`, `teacher` nem `classroom`: componentes recebem UiState simples.
- Toda tela funciona de 360 dp a 1280+ dp, com `AcademicBreakpoints`. UI tests em 360 e 1280.
- KDoc em toda API pública; textos da interface em português, iguais aos do canvas.
- Gitflow: uma `feature/prova-questoes-<n>` por fatia, saindo de `develop`, PR para `develop` (corpo com as linhas de atribuição do projeto). Review até limpo + CI verde, merge pela thread.

## Review Focus

1. Professor edita ou apaga a prova cadastrada durante a aplicação → reconexão do aluno ainda recebe as imagens (cópia no `ExamRun`). Teste na Task 7.
2. App do aluno fecha e reabre no meio da prova → mesmas pastas, resposta volta na caixa, nada com sufixo `-2`. Teste na Task 9.
3. "Professor" falso manda imagem corrompida, enorme ou com hash errado → aba mostra o aviso e o app segue. Teste na Task 8.
4. Aluno tenta colar texto de fora na caixa da dissertativa → bloqueado como no editor. Teste na Task 11.
5. Aluno com app v1.x conecta num professor v2 (protocolo 5 × 6) → recusa com aviso para atualizar (mecanismo existente). Teste de regressão na Task 7.

---

## Fatia 1 — modelo, regras e cadastro (branch `feature/prova-questoes-1-cadastro`)

Leva também o spec e este plano no primeiro commit.

### Task 1: Modelo de questão e regras

**Files:**
- Create: `classroom/src/main/kotlin/dev/playground/classroom/protocol/ExamQuestion.kt`
- Create: `classroom/src/main/kotlin/dev/playground/classroom/protocol/ExamQuestionRules.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/protocol/ExamQuestionRulesTest.kt`

**Interfaces — Produces:**
```kotlin
@Serializable sealed interface ExamQuestion {
    val statement: String; val imageId: String?; val project: Map<String, String>
    @Serializable @SerialName("essay") data class Essay(override val statement: String, override val imageId: String? = null, override val project: Map<String, String> = emptyMap()) : ExamQuestion
    @Serializable @SerialName("practical") data class Practical(/* mesmos campos */) : ExamQuestion
}
sealed interface QuestionProblem { // cada um com o texto exato da UI em `message`
    data class EmptyStatement(val index: Int); data class StatementTooLong(val index: Int)
    data class PracticalWithoutKotlin(val index: Int)
    data object MissingEssay; data object MissingPractical; data object TooManyEssays; data object TooManyPracticals
    data class TooLarge(val chars: Int)
}
object ExamQuestionRules {
    const val MAX_PER_KIND = 2; const val MAX_STATEMENT_CHARS = 10_000
    const val MAX_EXAM_CHARS = 300_000; const val MAX_ESSAY_ANSWER_CHARS = 20_000
    fun problems(questions: List<ExamQuestion>): List<QuestionProblem>
    fun sanitizeProject(project: Map<String, String>): Map<String, String> // AssignmentRules.sanitize
    fun totalChars(questions: List<ExamQuestion>): Int
}
```
Textos: `MissingEssay` = "Falta pelo menos uma questão dissertativa.", `MissingPractical` = "Falta pelo menos uma questão prática.", `EmptyStatement` = "O enunciado da questão N não pode ficar vazio.", `TooLarge` = "A prova passou do limite de 300 mil caracteres (X mil)." `PracticalWithoutKotlin` = "O projeto da questão N não tem nenhum arquivo .kt."

- [ ] Teste: `problems` vazio para (1 essay, 1 practical); `MissingPractical` para (2 essay); `TooManyEssays` para 3 essays; `EmptyStatement(0)` para enunciado "  "; `StatementTooLong` com 10 001 chars; `PracticalWithoutKotlin` para projeto só com `README.md`; prática sem projeto é válida; `TooLarge` com projeto de 300 001 chars; ida e volta JSON preserva o tipo (`"type":"essay"`).
- [ ] Rodar `./gradlew :classroom:test --tests '*ExamQuestionRulesTest*'` → falha; implementar; passa.
- [ ] Commit.

### Task 2: Regras de imagem

**Files:**
- Create: `classroom/src/main/kotlin/dev/playground/classroom/protocol/ExamImageRules.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/protocol/ExamImageRulesTest.kt`

**Interfaces — Produces:**
```kotlin
enum class ImageFormat(val extension: String) { PNG("png"), JPEG("jpg") }
sealed interface ImageCheck { data class Ok(val format: ImageFormat, val width: Int, val height: Int) : ImageCheck; data class Refused(val message: String) : ImageCheck }
object ExamImageRules {
    const val MAX_BYTES = 512_000; const val MAX_SIDE = 4096
    fun check(bytes: ByteArray): ImageCheck   // assinatura + ImageIO só no cabeçalho (ImageReader.getWidth/Height), nunca decodifica a imagem toda
    fun sha256(bytes: ByteArray): String      // hex minúsculo
}
```
Texto de tamanho: "A imagem tem X KB; o limite é 500 KB. Reduza e tente de novo." Formato: "Use uma imagem PNG ou JPEG." Lado: "A imagem passa de 4096 px de lado."

- [ ] Teste: PNG 10×10 gerado em memória → `Ok(PNG,10,10)`; JPEG → `Ok(JPEG…)`; GIF → Refused formato; bytes `.png` falsos (texto) → Refused formato; 512 001 bytes → Refused com "501 KB"; PNG 5000×1 → Refused lado; `sha256("abc")` = `ba7816bf…15ad`.
- [ ] Falha → implementar → passa → commit.

### Task 3: `ExamTemplate` v2, imagens no disco e provas antigas

**Files:**
- Modify: `classroom/src/main/kotlin/dev/playground/classroom/teacher/ExamTemplateStore.kt`
- Create: `classroom/src/main/kotlin/dev/playground/classroom/teacher/ExamImageStore.kt`
- Test: `classroom/src/test/kotlin/dev/playground/classroom/teacher/ExamTemplateStoreTest.kt` (estender), `ExamImageStoreTest.kt`

**Interfaces:**
- Consumes: Task 1, Task 2.
- Produces:
```kotlin
@Serializable data class ExamTemplate(
    val id: String, val title: String,
    val questions: List<ExamQuestion> = emptyList(),
    val durationMinutes: Int?,
    /** Só para ler o formato antigo; nunca gravado de novo. */
    @SerialName("files") val legacyFiles: Map<String, String>? = null,
) { val isComplete: Boolean } // ExamQuestionRules.problems(questions).isEmpty()
class ExamImageStore(dir: Path) {
    fun put(bytes: ByteArray): Result<String>        // valida com ExamImageRules; id = UUID + extensão
    fun read(imageId: String): ByteArray?           // id inseguro (barra, "..") → null
    fun copy(imageId: String): Result<String>
    fun remove(imageId: String)
}
class ExamTemplateStore(file: Path, images: ExamImageStore) {
    fun add(title: String, questions: List<ExamQuestion>, durationMinutes: Int?): Result<ExamTemplate>
    fun update(id: String, title: String, questions: List<ExamQuestion>, durationMinutes: Int?): Result<Unit>
    fun duplicate(id: String): Result<ExamTemplate>  // copia as imagens
    fun remove(id: String): Result<Unit>             // apaga só as imagens que nenhuma outra prova usa
    fun all(): List<ExamTemplate>                    // converte legado
}
```
Legado: `legacyFiles != null && questions.isEmpty()` → uma `Practical(statement = "(enunciado na pasta do projeto)", project = legacyFiles)`; fica incompleta. `add`/`update` recusam (Result.failure com o `message` do primeiro problema) qualquer prova com problemas: salvar sempre exige prova completa; o legado só é lido. Imagens em `dataDir/imagens-das-provas/`. Ao editar, imagem que saiu da prova é removida.
- [ ] Testes: JSON antigo (`{"id":"a","title":"T","files":{"Main.kt":"x"},"durationMinutes":45}`) vira prova incompleta com 1 prática; `add` com 2 essay recusa; `duplicate` gera imageIds novos com os mesmos bytes; `remove` não apaga imagem usada por outra prova; `update` que troca imagem apaga a velha; `ExamImageStore.read("../x")` = null.
- [ ] Falha → implementar → passa → atualizar `teacher/.../Main.kt` para passar `ExamImageStore(dataDir.resolve("imagens-das-provas"))` → commit.

### Task 4: Estado do editor de prova (professor)

**Files:**
- Create: `teacher/src/main/kotlin/dev/playground/teacher/presentation/ExamEditorState.kt`
- Remove: `teacher/.../presentation/ExamTemplateForm.kt` e seu teste (substituídos)
- Test: `teacher/src/test/kotlin/dev/playground/teacher/presentation/ExamEditorStateTest.kt`

**Interfaces — Produces:**
```kotlin
data class QuestionDraft(val key: String, val kind: QuestionKind, val statement: String, val image: ImageDraft?, val project: ProjectDraft?, val imageError: String?)
enum class QuestionKind { ESSAY, PRACTICAL }
data class ImageDraft(val imageId: String?, val bytes: ByteArray, val sizeText: String, val name: String) // imageId nulo: nova
data class ProjectDraft(val name: String, val files: Map<String, String>) { val summary: String } // "login-inicial · 3 arquivos"
data class ExamEditorState(val id: String?, val title: String, val timed: Boolean, val minutesText: String, val questions: List<QuestionDraft>) {
    val essayCount: Int; val practicalCount: Int
    val canAddEssay: Boolean; val canAddPractical: Boolean
    val compositionText: String   // "Dissertativas 2 de 2 · Práticas 1 de 2"
    val sizeText: String          // "Tamanho: 41 mil de 300 mil caracteres"
    val errors: List<String>      // título, duração (5 a 360) e ExamQuestionRules
    val canSave: Boolean
    fun addQuestion(kind: QuestionKind): ExamEditorState
    fun move(key: String, delta: Int): ExamEditorState
    fun remove(key: String): ExamEditorState
    fun edit(key: String, change: (QuestionDraft) -> QuestionDraft): ExamEditorState
    fun attachImage(key: String, name: String, bytes: ByteArray): ExamEditorState // ExamImageRules.check; erro vai para imageError
    companion object { fun empty(): ExamEditorState; fun from(template: ExamTemplate, images: (String) -> ByteArray?): ExamEditorState }
}
```
- [ ] Testes: `empty()` tem 1 essay + 1 practical vazias e `canSave=false`; `addQuestion(ESSAY)` duas vezes → `canAddEssay=false`; `attachImage` com 600 KB → `imageError` com "586 KB" e imagem antiga mantida; `move` troca ordem; `from(legado)` tem erro "Falta pelo menos uma questão dissertativa."; duração "4" → erro "Entre 5 minutos e 6 horas.".
- [ ] Falha → implementar → passa → commit.

### Task 5: Componentes do editor no designsystem

**Files:**
- Create: `designsystem/src/main/kotlin/dev/playground/designsystem/components/QuestionEditorCard.kt` (inclui `ImageAttachmentField`, `ProjectAttachmentField`)
- Test: `designsystem/src/test/kotlin/dev/playground/designsystem/components/QuestionEditorCardTest.kt`
- Modify: `designsystem/README.md`

**Interfaces — Produces:**
```kotlin
data class QuestionEditorUiState(val number: Int, val kindLabel: String, val isPractical: Boolean, val statement: String,
    val image: ImageBitmap?, val imageCaption: String?, val imageError: String?, val projectSummary: String?,
    val canMoveUp: Boolean, val canMoveDown: Boolean)
data class QuestionEditorActions(val onStatementChange: (String) -> Unit, val onPickImage: () -> Unit, val onRemoveImage: () -> Unit,
    val onPickProject: () -> Unit, val onRemoveProject: () -> Unit, val onMoveUp: () -> Unit, val onMoveDown: () -> Unit, val onRemove: () -> Unit)
@Composable fun QuestionEditorCard(state: QuestionEditorUiState, actions: QuestionEditorActions, modifier: Modifier = Modifier)
```
Abaixo de `AcademicBreakpoints` Compact, mover/excluir vão para o menu "⋮" (`Menus.kt`). Visual: prancheta `Professor-4` e `Professor-4b`.
- [ ] UI tests em 360 e 1280: mostra "Questão 3" e "Prática"; em 360 "Excluir" só aparece depois de abrir "⋮"; erro de imagem aparece com o texto do estado; "Remover" da imagem chama `onRemoveImage`.
- [ ] Falha → implementar → passa → atualizar README do designsystem → commit.

### Task 6: Tela "Nova prova / Editar prova" e lista

**Files:**
- Modify: `teacher/.../ui/components/ExamTemplateDialog.kt` (vira editor com coluna "Dados da prova" + "Composição" e lista de `QuestionEditorCard`; janela `PlaygroundDialog` redimensionável)
- Modify: `teacher/.../presentation/TeacherViewModel.kt`, `ExamTemplateRowMapper.kt`, `ui/components/ExamTemplatesPanel.kt`, `ui/TeacherActions.kt`
- Test: `ExamTemplateDialogTest.kt`, `ExamTemplateRowMapperTest.kt`, `ExamTemplatesPanelTest.kt`, `TeacherViewModelTest.kt` (estender)

**Interfaces:**
- Consumes: Tasks 3, 4, 5.
- Produces: `TeacherViewModel.saveExamTemplate(state: ExamEditorState, onSaved: (templateId: String) -> Unit)`; `TeacherViewModel.editorFor(id: String?): ExamEditorState`; `ExamTemplateRow` ganha `compositionText: String` ("2 dissertativas · 1 prática") e `incompleteText: String?` ("Incompleta: falta a questão dissertativa"); `filesText` sai. Linha incompleta mostra "Editar" no lugar de "Aplicar…"; `applyExamTemplate` recusa prova incompleta com aviso.
- [ ] Testes: linha de prova legada mostra "Incompleta…" e não tem "Aplicar…"; salvar com problema deixa "Salvar prova" desabilitado; salvar ok chama `onSaved` com o id; escolher imagem passa pelo picker injetável (`ExamFilePicker` fake nos testes).
- [ ] Falha → implementar → passa → `./gradlew check` → commit → PR da fatia 1.

---

## Fatia 2 — protocolo v6 e imagens (branch `feature/prova-questoes-2-protocolo`)

### Task 7: Professor envia questões e imagens

**Files:**
- Modify: `classroom/.../protocol/Messages.kt`, `ClassroomProtocol.kt`, `teacher/ExamRegistry.kt`, `teacher/ClassroomServer.kt`, `teacher/src/.../TeacherViewModel.kt`
- Test: `ClassroomServerTest` / testes de protocolo existentes (estender), `ExamRegistryTest`

**Interfaces — Produces:**
```kotlin
@Serializable data class ImageRef(val id: String, val bytes: Int, val sha256: String)
@Serializable data class ExamQuestionInfo(val kind: String /* "essay" | "practical" */, val statement: String, val project: Map<String, String>, val image: ImageRef?)
// ExamInfo: troca `files` por `questions: List<ExamQuestionInfo>`
@Serializable @SerialName("exam-image") data class ExamImage(val examId: String, val imageId: String, val base64: String) : TeacherMessage
// ExamRun: troca `files` por `questions: List<ExamQuestion>` e `images: Map<String, ByteArray>` (cópia feita no start)
fun ExamRegistry.start(title: String, questions: List<ExamQuestion>, images: Map<String, ByteArray>, durationMinutes: Int?, target: ExamTarget = ExamTarget.AllFree): Boolean
fun ClassroomServer.startExam(title: String, questions: List<ExamQuestion>, images: Map<String, ByteArray>, durationMinutes: Int?, target: ExamTarget = ExamTarget.AllFree): Boolean
```
`ClassroomProtocol.VERSION = 6`. Onde hoje sai `ExamStarted` (início, troca de semestre, reconexão) sai logo depois um `ExamImage` por imagem. "Iniciar prova" rápido por pasta vira uma `Practical(statement = "Veja os arquivos do projeto.", project = arquivos)` (regra de composição só vale no cadastro).
- [ ] Testes: aluno fake recebe `ExamStarted` com 3 questões e depois 2 `ExamImage` com sha certo; reconexão recebe de novo as imagens mesmo depois de `ExamTemplateStore.remove` (Review Focus 1); cliente com protocolo 5 é recusado com o aviso existente (Review Focus 5); `startExam` por pasta gera 1 prática.
- [ ] Falha → implementar → passa → commit.

### Task 8: Aluno recebe e valida

**Files:**
- Modify: `classroom/.../student/ExamTracker.kt`, `ClassroomClient.kt`
- Test: `ExamTrackerTest.kt`, `ClassroomClientTest.kt` (estender)

**Interfaces — Produces:**
```kotlin
sealed interface QuestionImage { data object Loading : QuestionImage; data class Ready(val bytes: ByteArray) : QuestionImage; data object Failed : QuestionImage }
// ExamView: troca `files` por `questions: List<ExamQuestionInfo>` (projetos já sanitizados) e ganha `images: Map<String, QuestionImage>`
fun ExamTracker.image(examId: String, imageId: String, base64: String)
fun ExamTracker.imageTimedOut(examId: String)  // Loading há mais de 30 s vira Failed
```
Validação: imageId conhecido, base64 válido, tamanho = `ImageRef.bytes`, sha igual, `ExamImageRules.check` Ok. Qualquer falha → `Failed`. Imagem de outra prova é ignorada.
- [ ] Testes: imagem boa → `Ready`; sha errado → `Failed`; base64 inválido → `Failed`; 600 KB → `Failed`; id desconhecido ignorado; nova `ExamStarted` da mesma prova mantém as `Ready` (Review Focus 3).
- [ ] Falha → implementar → passa → `./gradlew check` → commit → PR da fatia 2.

---

## Fatia 3 — tela da prova no aluno e entrega (branch `feature/prova-questoes-3-aluno`)

### Task 9: Pastas da prova, restauração e entrega

**Files:**
- Create: `app/src/main/kotlin/dev/playground/app/exam/ExamWorkspace.kt`, `ExamFolderStore.kt`
- Modify: `app/.../classroom/ClassroomController.kt` (troca `examFolders` e `answersOf`), `presentation/PlaygroundViewModel.kt` (`importExam`), `Main.kt`, `workspace/WorkspaceStore.kt` (`lockFolders`)
- Test: `app/src/test/kotlin/dev/playground/app/exam/ExamWorkspaceTest.kt`

**Interfaces — Produces:**
```kotlin
@Serializable data class ExamFolders(val examId: String, val answers: String, val projects: Map<Int, String>) // índice da questão (1..N) → pasta
class ExamFolderStore(file: Path) { fun get(examId: String): ExamFolders?; fun put(folders: ExamFolders) } // JsonListFile, nunca lança
class ExamWorkspace(workspace: WorkspaceStore, store: ExamFolderStore) {
    fun open(view: ExamView): ExamFolders            // reaproveita o que está no store e ainda existe no disco
    fun answerPath(folders: ExamFolders, number: Int): String  // "<answers>/questao-N.md"
    fun readAnswer(folders: ExamFolders, number: Int): String
    fun writeAnswer(folders: ExamFolders, number: Int, text: String) // corta em 20 000
    fun delivery(folders: ExamFolders): Map<String, String>  // "questao-N.md" + "questao-N/<arquivo>"
    fun lock(folders: ExamFolders)
}
```
Pastas: respostas em `slug(título)`; prática N em `slug(título)-questao-N`. Prática sem projeto recebe `Main.kt` = `@Composable fun Questao{N}() { Text("Questão N") }` com imports. `.md` da pasta de respostas abre só leitura no editor.
- [ ] Testes: `open` cria `prova-1/questao-1.md` e `prova-1-questao-3/Login.kt`; segunda chamada `open` com store salvo não cria `prova-1-2` e `readAnswer` devolve o texto gravado (Review Focus 2); `delivery` tem `questao-1.md` e `questao-3/Login.kt`; prática sem projeto tem `Main.kt` que compila (usar o motor de teste do `engine`); `lock` trava todas as pastas.
- [ ] Falha → implementar → passa → commit.

### Task 10: Componentes da questão no designsystem

**Files:**
- Create: `designsystem/.../components/ExamQuestionTabs.kt`, `QuestionStatement.kt`, `EssayAnswerField.kt`, `ImageViewerDialog.kt`
- Test: `designsystem/src/test/.../ExamQuestionComponentsTest.kt`

**Interfaces — Produces:**
```kotlin
data class QuestionTabUiState(val label: String /* "Questão 1" */, val kindLabel: String, val answered: Boolean)
@Composable fun ExamQuestionTabs(tabs: List<QuestionTabUiState>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) // Compact: lista de seleção "Questão 1 de 3 · Dissertativa"
sealed interface StatementImageUiState { data object None; data object Loading; data class Ready(val image: ImageBitmap); data object Failed }
@Composable fun QuestionStatement(text: String, image: StatementImageUiState, onOpenImage: () -> Unit, modifier: Modifier = Modifier)
@Composable fun EssayAnswerField(value: String, onValueChange: (String) -> Unit, savedText: String?, counterText: String, enabled: Boolean, pasteGuard: Modifier, modifier: Modifier = Modifier)
@Composable fun ImageViewerDialog(title: String, image: ImageBitmap, onClose: () -> Unit) // PlaygroundDialog; − / Caber / + / Fechar
```
Textos: "Clique para ampliar", "Sua resposta", "A imagem não chegou. Avise o professor.", "Salvo há 1 s em …", "412 de 20 000 caracteres".
- [ ] UI tests 360/1280: em 360 as abas viram seletor; `Failed` mostra o aviso; clique na imagem chama `onOpenImage`; `enabled=false` não aceita digitação; aba com `answered` tem descrição "respondida".
- [ ] Falha → implementar → passa → README → commit.

### Task 11: Painel "Prova" no app do aluno

**Files:**
- Create: `app/.../ui/components/exam/ExamPanel.kt`, `app/.../presentation/ExamPanelViewModel.kt` (ou estado dentro do `PlaygroundViewModel`, seguindo o padrão atual)
- Modify: layout principal do aluno (onde ficam os `CollapsiblePanel`), `Main.kt`
- Test: `ExamPanelTest.kt`, `ExamPanelViewModelTest.kt`

**Interfaces:**
- Consumes: Tasks 8, 9, 10; o modificador de bloqueio de colar já usado no `CodeEditor` (`ExamModeController`).
- Produces: `ExamPanelUiState(tabs, selected, statement, image, essay: EssayUiState?, project: ProjectUiState?)`; ações `select(i)`, `typeAnswer(text)` (grava com debounce 500 ms), `openProject(i)`, `openImage(i)`.

Painel aparece quando a prova começa e some no fim (fica só leitura até sumir). Expanded: à esquerda do editor. Medium: Prova aberta, Editor e Preview recolhidos; "Abrir Login.kt" abre o editor e recolhe a Prova. Compact: abas Prova/Editor/Preview.
- [ ] Testes: digitar grava `questao-1.md` depois de 500 ms (relógio de teste); colar de fora é bloqueado (Review Focus 4); 360 mostra abas Prova/Editor/Preview; fim da prova desabilita a caixa; aba vira "respondida" com texto não vazio.
- [ ] Falha → implementar → passa → `./gradlew check` → capturas 360/720/1280 → commit → PR da fatia 3.

---

## Fatia 4 — prévia da prova no professor (branch `feature/prova-questoes-4-previa`)

### Task 12: Prévia "como o aluno vê" e conferência

**Files:**
- Create: `teacher/.../presentation/ExamCheck.kt`, `teacher/.../ui/components/ExamPreviewWindow.kt`
- Modify: `TeacherViewModel.kt` (abre a prévia depois de salvar e por "Ver como o aluno"), `ExamTemplatesPanel.kt`
- Test: `ExamCheckTest.kt`, `ExamPreviewWindowTest.kt`

**Interfaces:**
- Consumes: Tasks 3, 10.
- Produces: `data class CheckItem(val ok: Boolean, val text: String)`; `object ExamCheck { fun of(template: ExamTemplate, images: (String) -> ByteArray?): List<CheckItem> }`; `@Composable fun ExamPreviewWindow(state: ExamPreviewUiState, onClose: () -> Unit, onEdit: () -> Unit)` com largura 360/720/1280.

Itens: "2 dissertativas e 1 prática"; "2 imagens abrem (38 KB cada)" ou falha por imagem; "Projeto da questão N: X arquivos, com .kt"; "Tamanho: X mil de 300 mil caracteres"; aviso (ok=false, não bloqueia) "Questão N não tem imagem (ok se for de propósito)". Tempo parado, caixa desabilitada, projeto com "Ver arquivos". Sem compilar.
- [ ] Testes: `ExamCheck` com imagem apagada do disco → item false "A imagem da questão 1 não abre"; janela em 360 mostra seletor de questão; "Voltar e editar" chama `onEdit`.
- [ ] Falha → implementar → passa → `./gradlew check` → commit → PR da fatia 4.

---

## Fatia 5 — salvar preview como imagem (branch `feature/prova-questoes-5-salvar-preview`)

### Task 13: Botão "Salvar como imagem"

**Files:**
- Create: `app/.../preview/PreviewImageExporter.kt`
- Modify: barra do painel Preview (componente atual), `PlaygroundViewModel.kt`
- Test: `PreviewImageExporterTest.kt`, teste de UI do botão

**Interfaces — Produces:** `class PreviewImageExporter(capture: PreviewCapture, chooser: SaveFileChooser) { suspend fun export(suggestedName: String): ExportResult }`; `sealed interface ExportResult { data class Saved(val path: Path, val width: Int, val height: Int); data object Cancelled; data class Failed(val message: String) }`. PNG em tamanho real (sem `PreviewFrameEncoder.scale`). Nome sugerido `<arquivo aberto sem extensão>.png`. Sem preview: botão desabilitado com dica "Rode o código para ter um preview."
- [ ] Testes: captura 412×732 grava PNG 412×732; chooser cancelado → `Cancelled`; captura nula → botão desabilitado; erro de disco → aviso, app segue.
- [ ] Falha → implementar → passa → `./gradlew check` → commit → PR da fatia 5.

---

## Fecho

### Task 14: Documentação, canvas e release v2.0.0

- [ ] README (seção de provas), CONTRIBUTING (protocolo v6), `designsystem/README.md` atualizados.
- [ ] Canvas: componentes novos no catálogo (`Sistema-1-componentes`), pranchetas "proposta" viram as telas atuais e substituem `Aluno-1-prova` e `Professor-0b-editar-prova`; registro em `Entregas-0-historico`.
- [ ] `release/v2.0.0` saindo de `develop`; regressivo (apps sob Xvfb: prova com 2+1 questões, imagem, reconexão, entrega, prova antiga incompleta, app v1 recusado); capturas em `/mnt/project-files/teste-regressivo/v2.0.0/`; PR para `main` com merge commit.
