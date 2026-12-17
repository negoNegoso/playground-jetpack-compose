# Compose Playground

Playground desktop (Windows, Linux e macOS) para escrever e rodar código
Jetpack Compose **offline**, com preview interativo ao lado do editor.
Feito para aulas e provas.

## Como funciona

0. Os arquivos ficam em `~/ComposePlayground`. Cada pasta de primeiro nível é
   um **projeto**; o preview mostra o projeto do arquivo aberto, compilando
   todos os `.kt` dele juntos (subpastas incluídas).
1. O aluno escreve `@Composable fun App()` em qualquer arquivo do projeto.
2. Após uma pausa na digitação, o código é compilado **dentro do próprio app**
   pelo compilador Kotlin embutido com o plugin do Compose (sem internet).
3. As classes geradas são carregadas num `ClassLoader` isolado que compartilha
   o runtime Compose do app, e o resultado é renderizado num painel próprio
   (`ComposePanel`). Clique, estado e animação funcionam normalmente.
4. Se o código do aluno lançar exceção, só o painel de preview cai; o erro
   aparece na tela e o editor continua funcionando.

## Módulos

| Módulo   | Responsabilidade |
|----------|------------------|
| `engine` | Compilação em memória (`SourceCompiler`, `EmbeddedKotlinCompiler`, `ClasspathProvider`). Não depende de UI. |
| `app`    | App Compose Desktop, dividido em pacotes: |
|          | `workspace`: arquivos e pastas (`WorkspaceStore`, `WorkspaceRepository` em disco ou memória, árvore). |
|          | `editor`: abas e destaque de sintaxe. |
|          | `examples`: catálogo de exemplos de aula (todos testados no CI). |
|          | `preview`: ponto de entrada e carregamento das classes compiladas. |
|          | `presentation`: `PlaygroundViewModel` e `PreviewPipeline`. |
|          | `ui`: tela e componentes sem estado próprio. |
|          | `classroom`: liga o playground à aula do professor (`ClassroomController`, status do aluno). |
| `designsystem` | Design "Academic Excellence" compartilhado pelos dois apps (cores, Hanken Grotesk embutida, botões, pílulas, cards e componentes). Ver [designsystem/README.md](designsystem/README.md). |
| `classroom` | Rede local professor/alunos, sem UI: protocolo JSON, descoberta por broadcast UDP, servidor do professor e cliente do aluno. |
| `updater` | Atualização automática sem UI: versão, `atualizacao.json` com SHA-256, download conferido e instalador por sistema. |
| `teacher` | App **Playground Professor** (Compose Desktop). |

## Bibliotecas e `build.gradle.kts`

As bibliotecas vêm **embutidas no instalador** (catálogo em
`engine/dependencies/LibraryCatalog`) e funcionam offline. Nada é baixado.

- **Já incluídas**, sem declarar: Compose (foundation, Material 3, animação),
  Navigation Compose, Lifecycle ViewModel Compose, Kotlin Coroutines,
  Kotlin Serialization JSON e Kotlin Datetime. O plugin de serialização está
  sempre ligado: `@Serializable` e rotas tipadas (`composable<Perfil>`) funcionam.
- **Opcionais**, declaradas no projeto: Material Icons Extended
  (`Icons.Filled.Home`...).

Cada projeto pode ter um `build.gradle.kts` na raiz, como no Android. O
playground lê só o bloco `dependencies { implementation("grupo:artefato:versão") }`
e aceita também a coordenada do Android. A tela **Bibliotecas** (barra do
topo) mostra o catálogo e adiciona ou remove a linha. Biblioteca fora do
catálogo vira erro no painel Problemas; versão diferente, linha que não é
`implementation("...")` e `import` de opcional não declarada viram aviso.

Para liberar uma biblioteca nova: adicione-a em `app/build.gradle.kts` e no
`LibraryCatalog` (o teste `LibraryCatalogVersionsTest` confere as versões) e
publique uma release; a atualização automática leva às máquinas da sala. Jar
de fora (pen drive, rede) não é aceito, por causa do modo prova.

## Rodando

```bash
./gradlew :app:run     # abre o playground
./gradlew :app:run -Dplayground.workspace=/outra/pasta   # usa outra pasta de trabalho
./gradlew test         # todos os testes
./gradlew koverHtmlReport   # cobertura em build/reports/kover/html
```

Requer JDK 17 ou mais novo para rodar o Gradle; o JDK 21 do projeto é baixado automaticamente.

## Modo prova (sempre ligado)

- O editor e a caixa de resposta da prova só aceitam colar o que foi copiado
  **dentro** do playground. Conteúdo de fora (navegador, outros apps) é
  bloqueado e o aluno vê um aviso. Copiar e colar entre arquivos do
  playground funciona normalmente.
- A regra fica em `ExamModeController` (hoje `AlwaysOnExamMode`); trocar a
  política não exige mudar o resto do app.
- "Exportar" salva o arquivo aberto, o projeto atual (.zip) ou tudo (.zip).
- "Salvar como imagem", na barra do **Preview**, grava o preview atual como
  PNG em tamanho real (nome sugerido: `<arquivo aberto>.png`). Serve para
  montar o wireframe de uma questão e funciona em aula e em prova. Fica
  desativado até o código ter um preview.

## Prova com questões

A prova cadastrada no Playground Professor é feita de questões, não mais de
uma pasta solta.

- **Editor do professor** (*Nova prova* / *Editar*): 1 ou 2 questões
  **dissertativas** e 1 ou 2 **práticas**, na ordem escolhida. Cada questão
  tem enunciado (até 10 000 caracteres) e pode ter uma **imagem** (PNG ou
  JPEG, até 500 KB e 4096 px de lado) e um **projeto** (pasta com `.kt`; na
  prática é opcional). A prova inteira (enunciados + projetos) vai até 300 mil
  caracteres e a entrega do aluno até 50 arquivos; o editor bloqueia o que
  passar disso.
- **Prévia:** ao salvar, abre "Ver como o aluno" (também na lista de provas
  cadastradas): a prova como o aluno vai ver, em 360, 720 ou 1280 dp, com a
  conferência ao lado.
- **Provas antigas** (de antes da v2.0.0) viram uma questão prática e
  aparecem como **incompletas**: edite e acrescente a dissertativa antes de
  aplicar. Nada é apagado.
- **Aluno:** o painel **Prova** mostra uma aba por questão, com enunciado,
  imagem (clique para ampliar) e, conforme o tipo, a caixa "Sua resposta"
  (dissertativa, salva sozinha enquanto digita) ou o botão que abre o projeto
  (prática).
- **Pastas do aluno:** `<prova>/` guarda as respostas (`questao-N.md`, só
  leitura no editor) e `<prova>-questao-N/` é o projeto de cada prática. Se o
  app fechar e abrir de novo durante a prova, as mesmas pastas voltam.
- **Entrega:** o professor recebe `questao-N.md` (dissertativas) e
  `questao-N/<arquivo>` (práticas). A prova rápida por pasta chega como uma
  prática só, em `questao-1/`.
- **Várias provas por aluno (v3.0.0):** o mesmo aluno pode estar em várias
  provas abertas ao mesmo tempo (ex.: LDDM e PDMII). O app mostra uma aba por
  prova (`ExamSwitcher`) acima dos painéis; cada prova tem tempo, questões,
  pastas e entrega próprios. No professor, *Aplicar* oferece *Todos os
  conectados* e deixa marcar quem já está em outra prova.

## Instaladores

O workflow **Instaladores** (`.github/workflows/instaladores.yml`) gera, em
máquinas do GitHub, um instalador por sistema para cada app: o
**Compose Playground** (alunos) e o **Playground Professor**. O JDK vai
embutido, então ninguém precisa instalar Java nem ter internet.

### Baixar a última versão

Os arquivos têm nome fixo, então estes links sempre baixam a última release
(é preciso estar logado no GitHub com acesso ao repositório):

| Sistema | Aluno | Professor |
|---------|-------|-----------|
| Windows | [ComposePlayground-windows.msi](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-windows.msi) | [PlaygroundProfessor-windows.msi](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-windows.msi) |
| Linux (Debian/Ubuntu) | [ComposePlayground-linux.deb](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-linux.deb) | [PlaygroundProfessor-linux.deb](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-linux.deb) |
| macOS Apple Silicon (M1 em diante) | [ComposePlayground-macos-apple-silicon.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-macos-apple-silicon.dmg) | [PlaygroundProfessor-macos-apple-silicon.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-macos-apple-silicon.dmg) |
| macOS Intel | [ComposePlayground-macos-intel.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-macos-intel.dmg) | [PlaygroundProfessor-macos-intel.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-macos-intel.dmg) |

### Como gerar

- **Versão para distribuir:** não crie tag à mão. Abra um PR
  `release/vX.Y.Z` -> `main` e faça o merge: o workflow *Gitflow* cria a tag
  e publica a *Release* com os instaladores e o `atualizacao.json`. Veja
  [CONTRIBUTING.md](CONTRIBUTING.md). (Uma tag `vX.Y.Z` criada à mão também
  publica a Release.)
- **Versão de teste em PR:** a cada push num pull request, o workflow publica
  a pre-release `pr-<número>` (versão `1.0.<execução>`) e comenta no PR os
  links diretos. Os links não mudam entre pushes e a pre-release é apagada
  quando o PR fecha.
- **Teste rápido:** aba *Actions* > *Instaladores* > *Run workflow*. Os
  arquivos ficam em *Artifacts* no fim da execução.

Localmente: `./gradlew :app:packageDistributionForCurrentOS` (ou `:teacher:`; gera só o
instalador do sistema em que você está; o Linux precisa de `fakeroot`).

### Instalando nas máquinas dos alunos

Os instaladores não são assinados, então o sistema avisa na primeira vez:

- **Windows:** o SmartScreen mostra "O Windows protegeu o computador".
  Clique em *Mais informações* > *Executar assim mesmo*. A instalação é por
  usuário (não pede administrador) e cria atalho no menu Iniciar e na área
  de trabalho.
- **macOS:** arraste o app para *Aplicativos*. Na primeira vez, clique com o
  botão direito > *Abrir* > *Abrir*. Se aparecer "está danificado", rode
  `xattr -dr com.apple.quarantine /Applications/ComposePlayground.app`.
- **Linux:** `sudo apt install ./ComposePlayground-<versão>-linux.deb`.
  O app fica no menu em *Desenvolvimento*.

Os arquivos dos alunos ficam em `~/ComposePlayground` (pasta pessoal).
Se o app cair por um erro inesperado, o trabalho é gravado antes de fechar e o
erro fica registrado em `~/.compose-playground/erros/` (mande esse arquivo para
investigar).

## Playground Professor (rede local, sem internet)

O professor abre o **Playground Professor** e os playgrounds dos alunos na
mesma rede (cabo ou Wi-Fi) aparecem sozinhos, um card por computador, com o
estado do código (compila, erros). Quem sai da rede fica em vermelho com o
horário.

- **Descoberta:** o aluno pergunta em broadcast UDP (porta 47810) e o
  professor responde; a conexão é TCP (porta 47811). Só a máquina do
  professor recebe conexões, então os alunos não precisam liberar firewall.
- **Bolsões de rede:** se a busca não alcançar, o aluno usa "Conectar à
  aula…" e digita o endereço mostrado na tela do professor.
- **Identidade:** o nome do computador (sem login).
- **Aviso:** o professor liga/desliga o "Professor acompanhando" na tela do aluno.
- **Enunciado:** o professor envia um arquivo `.kt` ou uma pasta (para a turma
  ou um aluno). Vira uma pasta nova no playground, sem sobrescrever nada, e
  só abre (e roda) quando o aluno clica no arquivo.
- **Avisos:** mensagem para a turma ou um aluno, em destaque no playground.
- **Levantar a mão:** o aluno clica, o card fica amarelo no professor (por
  ordem de chegada) e "Atender" abaixa a mão nos dois lados.
- **Regra:** se algo da rede falhar, o playground abre e funciona
  normalmente, com o modo prova ligado.
- **Código ao vivo:** com o aviso ligado, o playground manda ao professor o
  código do projeto aberto (~2 s depois da última mudança), os problemas do
  compilador e uma foto do preview a cada ~3 s (só quando muda). No card, a
  miniatura mostra o preview; clicar abre a tela do aluno, com código somente
  leitura e o preview maior. Aviso desligado: o aluno para de enviar e o card
  mostra "Acompanhamento desligado".

Para rodar: `./gradlew :teacher:run`.

## Atualização automática

Cada release publica `atualizacao.json` (versão + SHA-256 de cada
instalador). Os apps só instalam um arquivo cujo hash confere.

- **Com internet:** os dois apps procuram `releases/latest/download/atualizacao.json`
  ao abrir (e a cada 6 h). As pre-releases de PR não contam.
- **Sem internet (aula):** o professor clica em *Baixar da internet* em casa
  (ou *Importar pasta…* com os arquivos da release) e leva os instaladores no
  Playground Professor. Na aula, cada playground mais antigo que se conecta
  baixa a versão nova da máquina do professor (HTTP, porta 47812).
- **Instalação:** o aviso "Versão X pronta" aparece no rodapé; *Atualizar e
  reiniciar* instala na hora, ou a instalação acontece ao fechar o app.
  Windows (MSI por usuário) e macOS (troca do `.app`) são automáticos; no
  Linux o `.deb` pede administrador, então o app mostra o comando.
- **v3.0.0 (protocolo 7):** alunos com a v2.x são recusados com o aviso para
  atualizar; o caminho é o mesmo da v2.0.0 abaixo (instaladores da v3 no
  Playground Professor antes da aula).
- **v2.0.0 (protocolo 6):** alunos com a v1.x são recusados, e a atualização
  deles vem do professor (porta 47812). Atualize o Playground Professor para
  a v2 e carregue nele os instaladores da v2 (*Baixar da internet* ou
  *Importar pasta…*) antes da aula.
- Rodando pelo Gradle (sem `-PappVersion`) a atualização fica desligada.

## Documentação

- [Guia do aluno](docs/guias/aluno.md) e [guia do professor](docs/guias/professor.md)
- [Arquitetura](docs/arquitetura.md)
- [Como contribuir e padrões de código](CONTRIBUTING.md)
- [Índice completo](docs/README.md)
