# designsystem

Design "Academic Excellence" compartilhado pelos dois apps (aluno e professor).
Fonte visual de referência: o canvas "Playground: fluxos e telas". Os nomes aqui
seguem o catálogo do canvas.

## Regras

- Tela só compõe componentes deste módulo. Nada de cor, tamanho ou forma solta na tela.
- Componente novo entra primeiro no catálogo do canvas, depois aqui, com o mesmo nome.
- Este módulo não depende de `app`, `teacher` nem `classroom`. Estado que vem do domínio
  fica no módulo dono, e o componente recebe um `...UiState` simples daqui.
- Todo componente precisa funcionar em 360, 720 e 1280 dp (responsividade obrigatória).

## Tokens

| Arquivo | O que tem |
|---------|-----------|
| `AcademicColors.kt` | Cores do tema claro e `AcademicExtraColors` (cores de estado: aviso, tinta de marca, estado desativado, texto secundário). |
| `AcademicCodeColors.kt` | Cores do destaque de sintaxe do código (palavras-chave, texto, comentário, número, anotação, função). |
| `AcademicTypography.kt` | Escala tipográfica (Hanken Grotesk embutida). |
| `AcademicShapes.kt` | Raios de canto (cards em 16 dp). |
| `AcademicSizes.kt` | Medidas fixas (barras, painéis, diálogos, imagem do enunciado, caixa da dissertativa, visualizador de imagem) e as larguras de painel em que a ação do cabeçalho vira ícone (`panelActionLabelMinWidth`) e a pílula de status sai (`panelStatusMinWidth`). |
| `AcademicPhoneFrame.kt` | Cores e medidas da moldura de celular do preview (`PhoneFrame`), normais e compactas (até `compactMaxWidth`, 360 dp). Cores fixas de aparelho, fora do tema, porque a moldura vive na composição isolada do preview. |
| `AcademicSpacing.kt` | Espaçamentos (`stackSm`, `stackMd`, `gutter`, …). |
| `AcademicBreakpoints.kt` | Faixas de largura: `Compact` até 600 dp, `Medium` até 840 dp, `Expanded` acima. `widthClassOf(dp)` diz a faixa. |
| `AcademicTheme.kt` | Monta o tema (`AcademicTheme { ... }`) e expõe `colors`, `spacing`. |

## Componentes (`components/`)

| Componente | Arquivo | Uso |
|------------|---------|-----|
| `PrimaryButton`, `SecondaryButton`, `ButtonSize` | `Buttons.kt` | Botões de ação, com estados (desativado incluído). |
| `PanelCard`, `PanelHeader` | `PanelCard.kt` | Cartão e cabeçalho de painel. O título fica em uma linha, com reticências. |
| `CollapsiblePanel`, `CollapseEdge` | `CollapsiblePanel.kt` | Painel que recolhe para uma faixa de 44 dp e reabre pelo botão com seta. `Start`/`End` viram faixa vertical (painéis laterais); `Bottom`, faixa horizontal. Quem chama escolhe o tamanho de cada estado no `modifier`. |
| `StatusPill`, `PillTone` | `StatusPill.kt` | Pílula de estado (tons de marca, aviso, sucesso, etc.). `maxLines` corta com reticências. |
| `UpdateBadge` | `UpdateBadge.kt` | Aviso de versão nova disponível. |
| `PlaygroundDialog`, `DialogButtons`, `FilledField` | `Dialogs.kt` | Diálogo padrão e seus campos e botões. |
| `NameDialog` | `NameDialog.kt` | Pede um nome (novo arquivo, nova pasta, renomear). |
| `AnnouncementBanner` | `AnnouncementBanner.kt` | Aviso do professor em destaque, acima do editor. |
| `OfflineBanner` | `OfflineBanner.kt` | Alerta de computadores fora da rede. |
| `StudentCard`, `StudentCardActions`, `StudentCardUiState` | `StudentCard.kt`, `StudentCardUiState.kt` | Card de um computador na grade do professor. |
| `PreviewThumbnail` | `PreviewThumbnail.kt` | Foto do preview do aluno, com legenda. |
| `CodeEditor`, `EditorNavigation` | `CodeEditor.kt`, `EditorNavigation.kt` | Editor de código com números de linha e pedido de navegação. |
| `KotlinSyntaxHighlighter` | `KotlinSyntaxHighlighter.kt` | Destaque de sintaxe para o editor. |
| `FileTreePanel`, `FileTreeActions`, `TreeRow` | `FileTreePanel.kt`, `TreeRow.kt` | Árvore de arquivos e suas ações. |
| `onEnter` | `KeyModifiers.kt` | Modificador: executa uma ação ao apertar Enter. |
| `ExamBar`, `ExamBarUiState` | `ExamBar.kt`, `ExamBarUiState.kt` | Faixa de uma prova em andamento (tempo, entregas, +5 min, encerrar). Uma por prova. |
| `ExamBand`, `ExamBandUiState` | `ExamBand.kt`, `ExamBandUiState.kt` | Faixa da prova no aluno: título, tempo, comprovante, recusa, aviso (ex.: questão grande demais) e "Entregar agora". Só desenha o texto pronto do estado. A prévia do professor usa a mesma faixa, com o tempo parado e sem o botão. Em janela compacta o botão desce para a linha de baixo. |
| `LibraryRow`, `LibraryRowUiState`, `LibraryRowStatus` | `LibraryRow.kt` | Biblioteca do catálogo na tela Bibliotecas: nome, coordenada e descrição; à direita Incluída, Adicionada + Remover ou Adicionar. Abaixo de 480 dp o estado desce para baixo do texto. |
| `ExamSwitcher`, `ExamSwitcherUiState`, `ExamTabUiState` | `ExamSwitcher.kt`, `ExamSwitcherUiState.kt` | Seletor das provas abertas do aluno, acima da `ExamBand` (v3.0.0: várias provas ao mesmo tempo). Uma aba por prova com título, tempo curto e ponto de "nova"; a escolhida fica destacada. Só aparece com 2 provas ou mais. Nunca quebra linha: em janela estreita rola de lado. |
| `ExamFilterRow` | `ExamFilterRow.kt` | Filtro da grade do professor por prova; quebra linha em janela estreita. |
| `QuestionEditorCard`, `QuestionEditorUiState`, `QuestionEditorActions` | `QuestionEditorCard.kt` | Cartão de uma questão no editor da prova: "Questão N" + chip do tipo, enunciado, imagem (miniatura, Trocar, Remover, erro) e projeto (resumo, Trocar, Remover). Até 600 dp, mover e excluir vão para o menu "⋮" (`OverflowMenuButton` aceita `description`). |
| `ExamQuestionTabs`, `QuestionTabUiState` | `ExamQuestionTabs.kt` | Abas das questões na tela da prova: "Questão N" + tipo, ativa em vermelho com traço, "✓" e descrição "respondida" quando respondida. Até 600 dp viram uma lista de seleção "Questão 1 de 3 · Dissertativa ▾". |
| `EssayQuestionBody`, `PracticalQuestionBody` | `ExamQuestionBody.kt` | Corpo de cada tipo de questão, abaixo das abas. `EssayQuestionBody`: enunciado em cima (até metade da altura, com rolagem própria) e o slot `answer` no resto, para a caixa esticar até o pé; o pai dá a altura. `PracticalQuestionBody`: enunciado e o slot `project` (botão que abre o projeto, ou a lista de arquivos na prévia), numa rolagem só. Usados pelo painel "Prova" do aluno e pela prévia do professor. |
| `QuestionStatement`, `StatementImageUiState`, `decodeStatementImage` | `QuestionStatement.kt` | Enunciado e imagem da questão (`None`, `Loading`, `Ready(bytes)`, `Failed`). A imagem cabe na largura, até 320 dp de altura, com "Clique para ampliar". `Failed` ou bytes que não decodificam (PNG truncado ou corrompido incluído) mostram "A imagem não chegou. Avise o professor."; nunca lança. |
| `EssayAnswerField` | `EssayAnswerField.kt` | Caixa "Sua resposta" da dissertativa, com "Salvo há…" e contador ("412 de 20 000 caracteres"). `enabled = false` não aceita digitação (prévia do professor). `fillHeight = true` (com altura dada pelo pai) estica o campo e deixa o "Salvo há…" e o contador no pé, sem rolar. Não decide nada sobre colar: o app bloqueia a cola de fora trocando o `LocalClipboard` em volta (`ProvideGuardedClipboard`), como no editor. |
| `ImageViewerDialog` | `ImageViewerDialog.kt` | Imagem ampliada em janela própria e redimensionável (`PlaygroundDialog`), com "−", "Caber", "+" e "Fechar"; rola quando o zoom passa da janela. Recebe o `ImageBitmap` de `decodeStatementImage`. |
| `PanelTabs` | `PanelTabs.kt` | Abas que trocam o painel mostrado em janela estreita (ex.: "Prova", "Editor", "Preview" durante a prova em 360 dp). Dividem a largura por igual; a escolhida fica em vermelho com traço. |
| `PanelActionButton` | `PanelActionButton.kt` | Ação no cabeçalho de um painel (ex.: "Salvar como imagem" no Preview), botão utilitário pequeno. `compact = true` deixa só o glifo (quadrado, sem a largura mínima do Material), com o rótulo como descrição e dica ao passar o mouse. Desativado, a dica mostra `hint` (ex.: "Rode o código para ter um preview."). |
| `PhoneFrame` | `PhoneFrame.kt` | Moldura de celular em volta do preview do aluno: corpo, tela arredondada, barra de status com hora, câmera e bateria. A tela ocupa o espaço recebido (sem tamanho fixo de aparelho); até 360 dp de largura a moldura fica compacta. Não lê o tema. Tags de teste em `PhoneFrameTags`. |
