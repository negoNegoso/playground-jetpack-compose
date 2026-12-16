# Dependências externas no playground (offline)

## Intenção
Desde o começo o playground ficou "só composables, sem dependências externas; evoluir depois". O Yuri pediu
para fechar essa pendência: o aluno precisa usar bibliotecas além do Compose básico, do jeito que faria num
projeto Android de verdade, mas **sem internet** na sala e com o **modo prova sempre ligado**.

## O que existe hoje (verificado no código)
- **Vários arquivos já funcionam.** Cada pasta de primeiro nível é um projeto, e o preview compila todos os
  `.kt` dele juntos, subpastas incluídas (`WorkspaceSnapshot.projectSources`, `EmbeddedKotlinCompiler`).
  Exemplos do catálogo já usam vários arquivos ("componentes/TarefaCard.kt", "Telas.kt"). Nada a fazer aqui,
  só documentar melhor.
- O compilador usa **todo o classpath do app** (`RuntimeClasspathProvider`), menos os jars do compilador.
  Na prática o aluno já consegue importar Compose, Material 3, Navigation, Lifecycle/ViewModel, coroutines,
  kotlinx-serialization e kotlinx-datetime (estes dois vêm por tabela), mas:
  - não existe lugar para **declarar** o que o projeto usa (o aluno não aprende o `dependencies { }`);
  - `@Serializable` não funciona (falta o plugin de serialização), e com ele a navegação com rotas tipadas
    (`composable<Home>`), que é o jeito atual do Navigation;
  - ícones (`Icons.Filled.Home`) não existem: o Material 3 do Compose 1.13 não traz mais os ícones;
  - importar algo que não existe dá só "Unresolved reference", sem dizer que a biblioteca não está disponível.
- Enunciados do professor já aceitam `.kts` (`AssignmentRules.TEXT_EXTENSIONS`).

## Metas
1. Cada projeto pode ter um `build.gradle.kts` com `dependencies { implementation("grupo:artefato:versão") }`,
   igual ao Android. O playground lê só esse bloco.
2. As bibliotecas vêm de um **catálogo embutido no instalador** (`LibraryCatalog`), offline.
   - **Já incluídas** (funcionam sem declarar, para não quebrar projetos antigos): Compose (runtime, ui,
     foundation, animation, Material 3), Navigation Compose, Lifecycle ViewModel Compose, kotlinx-coroutines,
     kotlinx-serialization-json e kotlinx-datetime.
   - **Opcionais** (só entram no classpath se declaradas): Material Icons Extended (ícones do Material,
     ~38 MB, por isso opcional: compilar sem ele é mais rápido).
   - Aceita também a coordenada do Android (`androidx.compose.material:material-icons-extended`,
     `androidx.navigation:navigation-compose`...), para o aluno poder copiar da documentação oficial.
3. Plugin de serialização sempre aplicado: `@Serializable` e rotas tipadas do Navigation funcionam.
4. Mensagens claras no painel Problemas, apontando para a linha do `build.gradle.kts`:
   - biblioteca fora do catálogo: erro "não está disponível offline", com a lista das disponíveis;
   - versão diferente da embutida: aviso "será usada a versão X, que vem com o playground";
   - linha que não é `implementation("...")` dentro de `dependencies`: aviso "linha ignorada";
   - `import` de uma biblioteca opcional não declarada: aviso na linha do import dizendo o que adicionar.
5. Tela **Bibliotecas** no app do aluno (botão na barra do topo; no menu "⋮" em janela estreita): lista o
   catálogo com estado (Incluída / Adicionada / Disponível) e um botão Adicionar/Remover que edita o
   `build.gradle.kts` do projeto aberto (cria o arquivo se não existir). Responsiva de 360 a 1280 dp.
6. Professor pode mandar um `build.gradle.kts` dentro do enunciado: o projeto do aluno já chega configurado.
7. Exemplo novo no catálogo de exemplos usando ícones e navegação com rota tipada (testado no CI).

## Não-metas
- Baixar do Maven na hora (sala sem internet; e quebraria o modo prova).
- Aluno importar `.jar` de fora (pen drive): seria cola vinda de fora do app. Proibido pelo modo prova.
- Professor mandar `.jar` pela rede: qualquer máquina pode se passar por professor (sem autenticação), e um
  jar é código arbitrário. Biblioteca nova entra no catálogo e sai numa release; a atualização automática
  (internet ou rede da aula) leva às máquinas.
- Gradle de verdade (plugins, `android { }`, version catalogs): só o bloco `dependencies` é lido.

## Anti-metas
- Projeto antigo, sem `build.gradle.kts`, parar de compilar.
- Erro no `build.gradle.kts` derrubar o app ou travar o preview sem mensagem.

## Abordagens consideradas
1. **Catálogo embutido + `build.gradle.kts` declarativo (escolhida).** Offline, seguro, ensina a sintaxe
   real do Gradle. Custo: biblioteca nova pede release (aceitável: o auto update já entrega pela rede da aula).
2. **Professor distribui jars pela rede.** Flexível, mas abre execução de código arbitrário por qualquer
   máquina que finja ser professor, e exige baixar transitivas na máquina do professor. Fica de fora.
3. **Só embutir mais bibliotecas, sem declaração.** Mais simples, mas não ensina `dependencies { }`, não dá
   mensagem útil e deixa o jar de ícones (38 MB) em toda compilação.

Decisão tomada pela thread em modo autônomo (instruções do projeto), registrada aqui e no PR.

## Desenho técnico
- `engine/dependencies`:
  - `Library` (id, coordenada, aliases, nome, descrição, versão, prefixos dos jars, pacotes, incluída por padrão).
  - `LibraryCatalog` (catálogo fixo; `find(coordenada)` aceita aliases).
  - `BuildScriptParser`: texto → `DependencyDeclaration(coordenada, versão?, linha)` + avisos. Lê comentários
    `//` e `/* */`, aspas simples de `implementation("...")`; ignora o que está fora de `dependencies { }`.
  - `DependencyResolver`: declarações → `Resolution(bibliotecas, diagnósticos)`, e `importHints(fontes)`.
  - `BuildScriptEditor`: adiciona/remove uma linha `implementation("...")` mantendo o resto do arquivo.
- `ClasspathProvider.compileClasspath(libraries)` exclui jars de bibliotecas opcionais não escolhidas;
  `compilerPlugins()` devolve Compose + serialização.
- `SourceCompiler.compile(sources, libraries = emptySet())`.
- App: `CompileRequest` ganha `buildScript`; `PreviewPipeline` resolve antes de compilar (erro no
  `build.gradle.kts` não compila e mostra o erro), e junta os diagnósticos. Snapshot passa a recompilar quando
  o `build.gradle.kts` do projeto muda.
- UI: componente `LibraryRow` no designsystem (catálogo do canvas primeiro); `LibrariesDialog` no app compõe
  `PlaygroundDialog` + `LibraryRow`.

## Fatias
1. Motor: catálogo, parser, resolvedor, classpath filtrado, plugin de serialização, ícones embutidos, pipeline
   do app e exemplo novo. Testes de unidade e de compilação real.
2. Tela Bibliotecas: canvas primeiro, `LibraryRow`, `LibrariesDialog`, botão na barra, `BuildScriptEditor`.
   UI tests em 360 e 1280 dp e capturas.
3. Documentação (README, arquitetura, guias do aluno e do professor) e release v1.6.0 com regressivo.

## Limites conhecidos
- Instalador fica ~38 MB maior (ícones).
- Ícones vêm da última versão publicada pela JetBrains (1.7.3), que não acompanha mais o Compose; funciona
  com o runtime atual (coberto por teste).
