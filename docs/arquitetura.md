# Arquitetura

Visão de alto nível do Compose Playground: módulos, dependências e os fluxos
principais. Para detalhes de cada etapa, veja os desenhos em
[`superpowers/specs`](superpowers/specs) e os planos em
[`superpowers/plans`](superpowers/plans).

## Módulos

```mermaid
graph TD
    app["app<br/>(playground do aluno)"] --> engine
    app --> designsystem
    app --> classroom
    app --> updater
    teacher["teacher<br/>(Playground Professor)"] --> designsystem
    teacher --> classroom
    teacher --> updater
```

| Módulo | Tipo | Responsabilidade | Depende de |
|---|---|---|---|
| `engine` | biblioteca JVM, sem UI | Compila código Kotlin + Compose em memória. | compilador Kotlin embutido |
| `designsystem` | biblioteca Compose | Tokens (cores, tipografia, espaçamento, formas, breakpoints) e componentes reutilizáveis dos dois apps. Espelha o catálogo do canvas de design. | Compose Desktop, Material 3 |
| `classroom` | biblioteca JVM, sem UI | Rede local professor/aluno: protocolo JSON por linha, descoberta UDP, servidor do professor, cliente do aluno, regras de prova. | coroutines, serialization |
| `updater` | biblioteca JVM, sem UI | Atualização automática: versão, manifesto `atualizacao.json`, download conferido por SHA-256 e instalador por sistema. | coroutines, serialization |
| `app` | aplicativo | Playground do aluno: editor, preview, modo prova, exportação, ligação com a aula. | todos acima |
| `teacher` | aplicativo | Playground Professor: grade da turma, enunciados, avisos, provas, distribuição de atualizações. | `designsystem`, `classroom`, `updater` |

Regras de dependência:

- Os módulos sem UI (`engine`, `classroom`, `updater`) não importam Compose de
  interface. Isso mantém o núcleo testável sem janela.
- `app` e `teacher` não dependem um do outro. O que é comum vai para
  `designsystem` (visual) ou `classroom` (rede e regras).
- Telas só compõem componentes do `designsystem`; cor, fonte e espaçamento
  soltos nas telas são tratados como dívida (veja a
  [auditoria](qualidade/2026-12-15-auditoria.md)).

## Camadas dentro dos apps

Os dois apps seguem o mesmo desenho, próximo de MVVM com fluxo de dados em
uma direção:

```
ui (Composables sem estado)  ->  ações  ->  ViewModel / Controller
         ^                                        |
         +---------- UiState (StateFlow) <--------+
```

- **`ui`**: telas e componentes que recebem estado e devolvem eventos
  (*state hoisting*). Não guardam regra de negócio.
- **`presentation`**: `PlaygroundViewModel` e `TeacherViewModel` expõem um
  `StateFlow` de estado imutável e recebem ações (`ViewModelActions`,
  `TeacherActions`). Mapeadores puros (`*Mapper`) convertem modelo em estado
  de tela e são testados sem UI.
- **Domínio e infraestrutura**: `workspace` (arquivos por trás de
  `WorkspaceRepository`, com implementação em disco e em memória),
  `exam` (política do modo prova atrás de `ExamModeController`; no aluno,
  `ExamWorkspace` cuida das pastas da prova e `ExamFolderStore` as guarda no
  disco),
  `classroom` (controlador da aula), `export`, `update`.
- O módulo `classroom` tem o pacote `classroom.storage` com `JsonListFile`:
  lista em arquivo JSON, gravada de uma vez e que guarda o arquivo
  corrompido como `<nome>.corrompido`. Os cadastros do professor
  (semestres, provas) e as pastas das provas do aluno usam o mesmo código.

Padrões usados com frequência:

| Padrão | Onde | Por quê |
|---|---|---|
| Repository | `WorkspaceRepository` | Trocar disco por memória nos testes. |
| Decorator | `GuardedClipboard` | Interceptar copiar/colar do editor sem mudar o campo de texto. |
| Strategy | `ExamModeController`, `Installer` (MSI, DMG) | Trocar a política ou o sistema sem mexer no resto. |
| Facade | `ClassroomServer` sobre os registros (`PresenceRegistry`, `LiveWorkRegistry`, `ExamRegistry`) | Um ponto de entrada para a rede, registros testáveis isolados. |
| Mapper puro | `StudentCardMapper`, `LiveCodeMapper`, `ExamBandMapper` | Regra de exibição testável sem Compose. |
| `UiState` no `designsystem` | `ExamBandUiState` (feito pelo `ExamBandMapper`, no `app`) | O componente recebe texto pronto; quem conhece o domínio fica no app. |
| Pipeline | `PreviewPipeline` | Debounce, compilação e carga do preview em etapas. |

## Fluxo: do código ao preview

1. O aluno digita no editor; `PlaygroundViewModel` atualiza o
   `WorkspaceStore`.
2. Após uma pausa, `PreviewPipeline` junta todos os `.kt` do projeto aberto e
   o `build.gradle.kts` da raiz dele. `DependencyResolver` confere as
   dependências declaradas contra o catálogo embutido (`LibraryCatalog`); erro
   ali não compila e vai para o painel Problemas. Depois chama `SourceCompiler`
   (`engine`) com as bibliotecas escolhidas.
3. `EmbeddedKotlinCompiler` compila em memória com os plugins do Compose e da
   serialização e o classpath do próprio app (`ClasspathProvider`); jars de
   bibliotecas opcionais não declaradas ficam de fora. Tudo offline.
4. `PreviewLoader` carrega as classes num `ClassLoader` isolado que
   compartilha o runtime Compose do app e procura `@Composable fun App()`.
5. `IsolatedPreviewHost` renderiza num `ComposePanel` próprio. Exceção do
   código do aluno derruba só o preview; o erro vai para o painel de
   diagnósticos.

## Fluxo: modo prova (sempre ligado)

- `GuardedClipboard` envolve a área de transferência do editor e registra o
  que foi copiado dentro do app.
- `PasteGuard` só deixa colar conteúdo que saiu do próprio playground.
- O mesmo bloqueio vale para a caixa de resposta da dissertativa: o painel
  "Prova" a envolve em `ProvideGuardedClipboard`, que troca o `LocalClipboard`
  pelo `GuardedClipboard`. Colar de fora mostra o aviso e não entra texto.
- A política fica em `ExamModeController` (hoje `AlwaysOnExamMode`). Não há
  botão nem senha para desligar: é regra fixa de produto.

## Fluxo: aula em rede local

```mermaid
sequenceDiagram
    participant A as Aluno (app)
    participant P as Professor (teacher)
    A->>P: DiscoveryRequest (UDP broadcast, porta 47810)
    P-->>A: DiscoveryResponse (endereço, porta TCP)
    A->>P: Hello (TCP 47811, versão do protocolo, nome do computador)
    P-->>A: Welcome ou Rejected (versão antiga + porta de atualização)
    loop aula
        A->>P: StatusChanged / CodeChanged / PreviewFrame / HandChanged
        P-->>A: SettingsChanged / AssignmentSent / AnnouncementSent / Exam*
        A-->>P: KeepAlive (5 s)
    end
    P-->>A: ExamStarted (título, tempo, questões)
    P-->>A: ExamImage (uma por imagem de enunciado)
    A->>P: ExamSubmission (questao-N.md e questao-N/...)
    P-->>A: ExamReceipt (código do comprovante)
```

- Uma mensagem JSON por linha (`JsonLineChannel`), limite de 1 milhão de
  caracteres por linha.
- `ClassroomProtocol.VERSION` sobe a cada mudança incompatível; o professor
  recusa versões antigas e oferece a atualização pela porta HTTP 47812.
  Versão atual: 6 (a prova leva as questões em `ExamStarted`, e cada imagem
  de enunciado vai logo depois, numa mensagem `ExamImage` própria).
- Só o professor recebe conexões, então os alunos não precisam liberar
  firewall.
- **Falha nunca trava o aluno:** qualquer erro de rede ou configuração é
  absorvido e o playground segue com o modo prova ligado.

## Fluxo: prova com questões

- **Cadastro (professor):** `ExamTemplateStore` guarda `ExamTemplate` com
  `ExamQuestion.Essay` e `ExamQuestion.Practical`. `ExamQuestionRules` (no
  `classroom`, usada pelos dois apps) é a regra única da composição e dos
  limites. Prova do formato antigo (`files`) é lida como uma prática e fica
  incompleta até alguém acrescentar a dissertativa.
- **Imagens:** ficam fora do JSON, em `ExamImageStore`. `ExamImageRules`
  confere formato pelos bytes (PNG ou JPEG), 500 KB e 4096 px de lado. Ao
  aplicar, as imagens são copiadas para a prova em andamento, então editar o
  cadastro depois não quebra o reenvio.
- **Envio:** `ExamStarted` leva `ExamInfo.questions` e, para cada imagem, um
  `ImageRef` (id, bytes, SHA-256). Cada imagem vai depois, numa mensagem
  `ExamImage`, e de novo na reconexão. O aluno confere tamanho, SHA-256 e se
  decodifica; qualquer falha mostra "A imagem não chegou. Avise o professor."
  e a prova segue.
- **Aluno:** `ExamPanelViewModel` monta o painel "Prova". `ExamWorkspace` cria
  `<prova>/` (respostas `questao-N.md`) e `<prova>-questao-N/` (um projeto por
  prática, com um `Main.kt` mínimo se o professor não mandou projeto).
  Durante a prova, a estrutura fica travada: `WorkspaceStore` recusa renomear
  ou apagar essas pastas e os `questao-N.md`, e os `questao-N.md` abrem só
  para leitura no editor. No fim, todas as pastas da prova ficam travadas.
- **Entrega:** `ExamWorkspace.delivery` monta `questao-N.md` e
  `questao-N/<arquivo>`; `ExamDeliveryRules.fit` mede antes de enviar e deixa
  de fora o que não cabe, e a faixa avisa qual questão ficou grande demais.
  A entrega automática do fim vale como no prazo se chegar até 60 s depois do
  encerramento (`ExamRegistry.END_GRACE_MILLIS`). Depois disso, só entra a
  entrega marcada como atrasada por rede, e ela **não substitui** a que já
  chegou no prazo.
- **Limites:** 2 questões de cada tipo; enunciado de até 10 000 caracteres;
  resposta dissertativa de até 20 000; enunciados + projetos até 300 mil
  caracteres; entrega de até 50 arquivos (respostas e projetos somados).

### Onde ficam os dados

| Onde | O quê |
|---|---|
| `~/.playground-professor/provas-cadastradas.json` | Provas cadastradas (professor). |
| `~/.playground-professor/imagens-das-provas/` | Imagens das questões, uma por id (`<id>.png` ou `<id>.jpg`). |
| `~/.playground-professor/entregas-provas/` | Entregas recebidas, uma pasta por prova e uma por computador. |
| `~/.playground-professor/provas-em-andamento/` | Provas da sessão (`ExamSessionStore`): o app do professor reabre com elas se fechar ou cair no meio (últimas 24 h). |
| `~/.compose-playground/pastas-das-provas.json` | Pastas de cada prova no aluno, por `examId` (as últimas 20), para o app reabrir as mesmas pastas. |
| `~/ComposePlayground/<prova>/` e `<prova>-questao-N/` | Respostas e projetos da prova (aluno). |
| `~/.compose-playground/erros/erro-<data>.txt` | Registro de cada erro inesperado do app do aluno (pilha e versão). |

### Gravação do trabalho do aluno

- Tudo que o aluno digita fica na memória na hora e vai para o disco depois de
  uma pausa (300 ms no editor, 500 ms na caixa da dissertativa) ou, digitando
  sem pausa, no máximo a cada 2 s.
- As gravações rodam no `saveScope` (pacote `crash`), que vive o app inteiro e
  não depende da janela: um erro não tratado na tela cancela o escopo dela, mas
  não as gravações.
- `CrashRecovery` grava tudo que estava pendente quando a janela cai (antes do
  aviso de erro padrão do Compose), quando o app é encerrado pelo sistema
  (gancho de saída da JVM) e quando outra thread lança um erro sem dono, e
  escreve o registro em `~/.compose-playground/erros/`. Só um encerramento
  brusco (falta de energia, `kill -9`) perde algo: no máximo os últimos 2 s.

## Fluxo: atualização automática

- Cada release publica `atualizacao.json` (versão, SHA-256 e tamanho de cada
  instalador), gerado por `.github/scripts/manifesto.py`.
- `UpdateManager` procura a versão nova numa `UpdateSource`, que pode ser a
  internet (`UpdateSource.internet()`, `releases/latest`) ou a máquina do
  professor (`UpdateSource.teacher()`, servida por `UpdateFileServer`). As
  duas falam HTTP do mesmo jeito.
- O arquivo só é instalado se o hash confere. `Installer` escolhe o caminho
  por sistema (MSI por usuário no Windows, troca do `.app` no macOS, comando
  `apt` mostrado no Linux).

## Build e entrega

- Gradle com *version catalog* (`gradle/libs.versions.toml`) e toolchain JDK 21
  baixada automaticamente.
- CI (`.github/workflows/ci.yml`) roda os testes em todo PR.
- `instaladores.yml` gera MSI, DEB e DMG dos dois apps; `gitflow.yml` cria a
  tag e faz o merge back. O fluxo de branches está em
  [CONTRIBUTING](../CONTRIBUTING.md).
