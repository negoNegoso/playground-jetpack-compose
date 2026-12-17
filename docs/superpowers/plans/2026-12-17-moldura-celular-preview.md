# Moldura de celular no preview — plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** O preview do aluno aparece dentro de uma moldura de celular (corpo, tela arredondada, câmera, barra de status), com a tela adaptando-se ao painel como hoje.

**Architecture:** Componente `PhoneFrame` (slot) no `designsystem`, com tokens próprios de "hardware" (não dependem do tema, porque a composição isolada do preview usa `MaterialTheme` padrão). O `IsolatedPreviewHost` passa a montar, dentro do `ComposePanel`, um `FramedPreviewContent`: fundo da cor do card → `PhoneFrame` → camada de captura → conteúdo do aluno. A captura continua só em volta do conteúdo.

**Tech Stack:** Kotlin, Compose Multiplatform Desktop, `runDesktopComposeUiTest`, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-17-moldura-celular-preview-design.md`

## Global Constraints
- A tela se adapta ao painel: sem tamanho fixo de aparelho, sem escala de densidade.
- O código do aluno continua no `ComposePanel` isolado; crash do preview não derruba o app.
- "Salvar como imagem" e o professor ao vivo continuam recebendo só a tela, sem moldura.
- Cores e medidas da moldura só por tokens do `designsystem`; nada de número solto no `app`.
- Nomes no código iguais aos do canvas: `PhoneFrame`, `AcademicPhoneFrame`.
- KDoc em toda API pública; textos em português.
- Base: `develop`. Quando o hotfix "preview recolhido" (PR 54) voltar para a develop, fazer merge da develop no branch antes do PR (a mudança dele é `release()` no fim do `IsolatedPreviewHost`; a nossa é dentro do `setContent`).

## Review Focus
1. Painel muito estreito (360 dp de janela, preview ~200 dp): moldura compacta e o conteúdo ainda recebe largura > 0. → teste na Task 2.
2. Painel muito baixo (ex.: 120 dp de altura): a barra de status e a borda não deixam a tela com altura negativa; o slot recebe altura ≥ 0 sem exceção. → teste na Task 2.
3. Clique no conteúdo do aluno continua chegando (moldura não intercepta toque). → teste na Task 4.
4. Foto do preview (salvar/professor) tem o tamanho da tela, não do painel inteiro. → teste na Task 4.
5. Virada de minuto: a hora da barra atualiza sem recompor o conteúdo do aluno (estado do aluno não reseta). → teste na Task 3 (formatação) e Task 4 (estado preservado após avanço de relógio).

---

### Task 1: Desenho no canvas (antes do código)

**Files:** canvas "Playground: fluxos e telas" (artifact `1QWHCL31fd4zc5V2JkNGBX`).

- [ ] Ler o canvas e a regra de organização (`/channel_private/canvas-design.md` na memória do projeto).
- [ ] Em "Design system · Catálogo de componentes": adicionar `PhoneFrame` (normal e compacto) e os tokens `AcademicPhoneFrame` com os valores da Task 2.
- [ ] Em "App do aluno": substituir a tela do playground pela versão com moldura em 1280, 720 e 360.
- [ ] Registrar a entrega no Histórico de entregas. Publicar com `edit_version`.

### Task 2: Tokens e `PhoneFrame` no designsystem

**Files:**
- Create: `designsystem/src/main/kotlin/dev/playground/designsystem/AcademicPhoneFrame.kt`
- Create: `designsystem/src/main/kotlin/dev/playground/designsystem/components/PhoneFrame.kt`
- Test: `designsystem/src/test/kotlin/dev/playground/designsystem/components/PhoneFrameTest.kt`
- Modify: `designsystem/README.md` (catálogo)

**Interfaces:**
- Produces:
  - `object AcademicPhoneFrame` com: `body = Color(0xFF1F1F1F)`, `screen = Color.White`, `statusContent = Color(0xFF1F1F1F)`, `bezel = 12.dp`, `bezelCompact = 6.dp`, `bodyCorner = 36.dp`, `bodyCornerCompact = 22.dp`, `statusBarHeight = 24.dp`, `statusBarHeightCompact = 20.dp`, `camera = 10.dp`, `compactMaxWidth = 360.dp` (largura do próprio frame até a qual vale o modo compacto). Raio da tela = raio do corpo − borda.
  - `@Composable fun PhoneFrame(time: String, modifier: Modifier = Modifier, content: @Composable () -> Unit)` — decide compacto pelo próprio tamanho (`BoxWithConstraints`); barra de status com `time` à esquerda, câmera ao centro, bateria (desenho com `Canvas`) à direita; `content` ocupa a área abaixo da barra, recortada com os cantos inferiores da tela. Texto com estilo explícito (12 sp, cor `statusContent`), sem ler `MaterialTheme`/`AcademicTheme`.
  - Tags: `PhoneFrameTags.STATUS_BAR = "phoneFrame.statusBar"`, `PhoneFrameTags.SCREEN = "phoneFrame.screen"`.

- [ ] **Step 1: Testes que falham** (`runDesktopComposeUiTest`):
  - `mostra a hora na barra de status`: `PhoneFrame("09:41") {}` → `onNodeWithText("09:41").assertIsDisplayed()`.
  - `em largura normal a tela fica dentro da borda`: janela 600×800, conteúdo `Box(Modifier.fillMaxSize().testTag("c"))` → largura de "c" = 600 − 2×12 dp; topo de "c" = 12 + 24 dp.
  - `em largura compacta a borda afina`: janela 300×600 → largura de "c" = 300 − 2×6 dp; topo = 6 + 20 dp.
  - `altura minima nao quebra`: janela 300×40 → sem exceção; altura de "c" ≥ 0.
- [ ] **Step 2:** `./gradlew :designsystem:test --tests '*PhoneFrameTest*'` → FAIL (não compila).
- [ ] **Step 3:** Implementar tokens e `PhoneFrame` com KDoc.
- [ ] **Step 4:** Mesmo comando → PASS.
- [ ] **Step 5:** Commit "designsystem: PhoneFrame e tokens da moldura de celular".

### Task 3: Hora da barra de status

**Files:**
- Create: `app/src/main/kotlin/dev/playground/app/ui/components/StatusBarClock.kt`
- Test: `app/src/test/kotlin/dev/playground/app/ui/components/StatusBarClockTest.kt`

**Interfaces:**
- Produces: `fun formatStatusBarTime(time: LocalTime): String` ("HH:mm", 24 h) e `@Composable fun rememberStatusBarTime(clock: java.time.Clock = Clock.systemDefaultZone()): State<String>` (atualiza no próximo minuto cheio, em loop).

- [ ] **Step 1:** Testes: `formatStatusBarTime(LocalTime.of(9, 5)) == "09:05"`; `formatStatusBarTime(LocalTime.of(23, 59, 59)) == "23:59"`.
- [ ] **Step 2:** `./gradlew :app:test --tests '*StatusBarClockTest*'` → FAIL.
- [ ] **Step 3:** Implementar (KDoc). O `delay` até o próximo minuto é `60_000 - (agora % 60_000)` ms.
- [ ] **Step 4:** PASS. **Step 5:** Commit "app: hora da barra de status do preview".

### Task 4: Preview dentro da moldura

**Files:**
- Modify: `app/src/main/kotlin/dev/playground/app/ui/components/IsolatedPreviewHost.kt`
- Create: `app/src/main/kotlin/dev/playground/app/ui/components/FramedPreviewContent.kt`
- Test: `app/src/test/kotlin/dev/playground/app/ui/components/FramedPreviewContentTest.kt`

**Interfaces:**
- Consumes: `PhoneFrame`, `AcademicPhoneFrame` (Task 2); `rememberStatusBarTime` (Task 3).
- Produces: `@Composable internal fun FramedPreviewContent(background: Color, layer: GraphicsLayer, time: String, content: @Composable () -> Unit)` — `Box(fillMaxSize, background)` → `PhoneFrame(time)` → `MaterialTheme { Surface(fillMaxSize + drawWithContent gravando em `layer`) { Box(fillMaxSize) { content() } } }`. O `IsolatedPreviewHost` lê `MaterialTheme.colorScheme.surfaceContainerLowest` (cor do `PanelCard`) **fora** do `ComposePanel` e passa como `background`; a hora vem de `rememberStatusBarTime()` dentro do `setContent`.

- [ ] **Step 1:** Testes (`runDesktopComposeUiTest`, 600×800):
  - `clique chega ao conteudo do aluno`: conteúdo com `Button` "Somar" e contador → clicar → texto "1".
  - `a camada de captura tem o tamanho da tela e nao do painel`: após `waitForIdle`, `layer.size.width` < 600 px e == largura do nó de tag `PhoneFrameTags.SCREEN`.
  - `trocar a hora nao reseta o estado do aluno`: `time` em `mutableStateOf("09:41")`; clicar "Somar", mudar para "09:42" → "09:42" visível e contador ainda "1".
- [ ] **Step 2:** `./gradlew :app:test --tests '*FramedPreviewContentTest*'` → FAIL.
- [ ] **Step 3:** Criar `FramedPreviewContent` e usá-lo no `setContent` do `IsolatedPreviewHost` (KDoc atualizado).
- [ ] **Step 4:** PASS; rodar também `CompiledPreviewInteractionTest`, `PreviewSaveImageTest`, `PreviewFrameEncoderTest` → PASS.
- [ ] **Step 5:** Commit "app: preview dentro da moldura de celular".

### Task 5: Verificação, docs e entrega

- [ ] `./gradlew check` → BUILD SUCCESSFUL.
- [ ] Rodar o app sob Xvfb e capturar o playground em 1280, 720 e 360 (e com o Preview recolhido) em `/mnt/project-files/moldura-celular/`.
- [ ] Atualizar `docs/guias/aluno.md` (frase sobre a moldura) e o Histórico do canvas com as capturas.
- [ ] Merge da develop (se o PR 54 já voltou), code review até limpo, PR para `develop`, CI verde, merge.
