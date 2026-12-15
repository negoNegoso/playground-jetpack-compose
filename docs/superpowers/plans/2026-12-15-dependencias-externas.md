# Dependências externas (offline) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** O aluno declara bibliotecas num `build.gradle.kts` do projeto e usa as do catálogo embutido, offline.

**Architecture:** O motor (`engine/dependencies`) lê o `build.gradle.kts`, resolve contra um catálogo fixo e
filtra o classpath do compilador. O app passa o arquivo ao pipeline e mostra os diagnósticos. A tela
Bibliotecas edita o arquivo.

**Tech Stack:** Kotlin 2.5, compilador embutido, Compose Multiplatform 1.13, kotlin-test, compose ui-test.

**Spec:** `docs/superpowers/specs/2026-12-15-dependencias-externas-design.md`

## Global Constraints
- Nome do arquivo: `build.gradle.kts`, na raiz do projeto (primeira pasta) ou na raiz do workspace.
- Coordenada do catálogo de ícones: `org.jetbrains.compose.material:material-icons-extended`, versão 1.7.3;
  alias `androidx.compose.material:material-icons-extended`.
- Projeto sem `build.gradle.kts` compila como hoje.
- Textos para o aluno em português.
- `designsystem` não depende de `engine`/`app`.

## Review Focus
- `build.gradle.kts` vazio, só com comentários ou com `dependencies {}` vazio: sem diagnóstico.
- Coordenada com espaços, aspas simples ou `implementation ("...")` com espaço: aceita (aspas simples não são Kotlin válido: aviso de linha ignorada).
- Bloco `dependencies` com chaves na mesma linha (`dependencies { implementation("x:y") }`): lido.
- `build.gradle.kts` dentro de subpasta do projeto: ignorado (só a raiz do projeto vale).
- Remover pela tela uma biblioteca declarada duas vezes: remove todas as linhas dela.

---

### Task 1: Catálogo e leitura do `build.gradle.kts` (engine)

**Files:**
- Create: `engine/src/main/kotlin/dev/playground/engine/dependencies/Library.kt`, `LibraryCatalog.kt`,
  `BuildScriptParser.kt`, `DependencyResolver.kt`
- Test: `engine/src/test/kotlin/dev/playground/engine/dependencies/BuildScriptParserTest.kt`, `DependencyResolverTest.kt`

**Interfaces (Produces):**
- `data class Library(id: String, coordinates: String, version: String, name: String, description: String, includedByDefault: Boolean, aliases: List<String>, jarPrefixes: List<String>, packages: List<String>)`
- `object LibraryCatalog { val all: List<Library>; fun find(coordinates: String): Library? }`
- `object BuildScriptParser { const val FILE_NAME = "build.gradle.kts"; fun parse(text: String): ParsedBuildScript }`
  com `ParsedBuildScript(declarations: List<DependencyDeclaration>, ignoredLines: List<Int>)` e
  `DependencyDeclaration(coordinates: String, version: String?, line: Int)`.
- `class DependencyResolver(catalog: List<Library> = LibraryCatalog.all) { fun resolve(buildScript: String?): Resolution; fun importHints(sources: List<SourceFile>, selected: Set<Library>): List<Diagnostic> }`,
  `Resolution(libraries: Set<Library>, diagnostics: List<Diagnostic>)`; diagnósticos com `file = "build.gradle.kts"`.

- [ ] Testes do parser: declaração simples com versão; sem versão; bloco em uma linha; comentários `//` e `/* */` ignorados; fora de `dependencies` ignorado; linha estranha dentro do bloco vai para `ignoredLines`; texto vazio sem nada.
- [ ] Testes do resolvedor: `null` → só as incluídas por padrão, sem diagnóstico; ícones declarados → ícones no conjunto; alias Android → mesma biblioteca; desconhecida → ERROR na linha com "não está disponível offline"; versão diferente → WARNING com "1.7.3"; `importHints` com `import androidx.compose.material.icons.Icons` sem declarar → WARNING na linha do import citando `implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")`.
- [ ] Implementar; `./gradlew :engine:test` verde; commit.

### Task 2: Classpath filtrado, plugin de serialização e ícones embutidos

**Files:**
- Modify: `engine/.../ClasspathProvider.kt`, `EmbeddedKotlinCompiler.kt`, `SourceCompiler.kt`, `engine/build.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Test: `engine/src/test/.../RuntimeClasspathProviderTest.kt`, teste de compilação real com `@Serializable`

**Interfaces:**
- `ClasspathProvider.compileClasspath(libraries: Set<Library>): List<Path>` (exclui jars de opcionais não escolhidas); `compilerPlugins(): List<Path>` (Compose + `kotlin-serialization-compiler-plugin-embeddable`).
- `SourceCompiler.compile(sources: List<SourceFile>, libraries: Set<Library> = emptySet())`.

- [ ] Teste: classpath falso com `material-icons-extended-desktop-1.7.3.jar` some sem a biblioteca e aparece com ela; plugin de serialização encontrado.
- [ ] Teste de compilação real: `@Serializable data class Rota(val id: Int)` compila (engine test runtime ganha serialization-core).
- [ ] Ícones e plugin no build (`app`: `implementation(libs.compose.material.icons.extended)`; `engine`: `runtimeOnly(libs.kotlin.serialization.compiler.plugin.embeddable)`); commit.

### Task 3: Pipeline do app e exemplo

**Files:**
- Modify: `app/.../presentation/PreviewPipeline.kt`, `PlaygroundViewModel.kt`, `workspace/WorkspaceSnapshot.kt`, `examples/ExampleCatalog.kt`
- Test: `PreviewPipelineTest`, `WorkspaceSnapshotTest`, teste dos exemplos existente

**Interfaces:**
- `CompileRequest(project: String?, sources: Map<String, String>, buildScript: String? = null)`
- `WorkspaceSnapshot.buildScript(path: String): String?` (o `build.gradle.kts` da raiz do projeto de `path`).

- [ ] Testes: erro no `build.gradle.kts` → `PreviewState.CompileError(1)` sem chamar o compilador, diagnóstico com caminho `projeto/build.gradle.kts`; bibliotecas resolvidas chegam ao compilador; dicas de import entram nos diagnósticos; `buildScript` ignora subpastas.
- [ ] Exemplo "Ícones e rotas tipadas" (com `build.gradle.kts`) compila no teste do catálogo.
- [ ] Commit, PR fatia 1 → develop.

### Task 4: Tela Bibliotecas (fatia 2)

**Files:**
- Canvas: `LibraryRow` no catálogo, prancheta "Aluno · Bibliotecas do projeto" (1280, 720, 360) e fluxo.
- Create: `designsystem/.../components/LibraryRow.kt` (+ `LibraryRowStatus { Included, Added, Available }`),
  `engine/.../dependencies/BuildScriptEditor.kt`, `app/.../ui/components/LibrariesDialog.kt`
- Modify: `TopBar.kt` (ação "Bibliotecas"; overflow em Compact), `PlaygroundScreen.kt`, `PlaygroundViewModel.kt` (`toggleLibrary(library)`), `ViewModelActions.kt`
- Test: `BuildScriptEditorTest`, `LibraryRowTest` (ui), `LibrariesDialogTest` (ui 360 e 1280), `PlaygroundViewModelTest`

- [ ] `BuildScriptEditor.add(text: String?, library: Library): String` cria arquivo mínimo ou insere no bloco; `remove(text, library): String` tira todas as linhas da biblioteca (aliases incluídos).
- [ ] UI e testes; capturas reais em 1280/720/360; canvas atualizado com o entregue; commit, PR.

### Task 5: Documentação e release
- [ ] README (seção "Bibliotecas e build.gradle.kts"), `docs/arquitetura.md`, `docs/guias/aluno.md` e `professor.md`, `designsystem/README.md`.
- [ ] Release v1.6.0 pelo gitflow, com regressivo.
