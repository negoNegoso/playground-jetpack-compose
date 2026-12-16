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
| `LibraryRow`, `LibraryRowUiState`, `LibraryRowStatus` | `LibraryRow.kt` | Biblioteca do catálogo na tela Bibliotecas: nome, coordenada e descrição; à direita Incluída, Adicionada + Remover ou Adicionar. Abaixo de 480 dp o estado desce para baixo do texto. |
| `ExamFilterRow` | `ExamFilterRow.kt` | Filtro da grade do professor por prova; quebra linha em janela estreita. |
| `QuestionEditorCard`, `QuestionEditorUiState`, `QuestionEditorActions` | `QuestionEditorCard.kt` | Cartão de uma questão no editor da prova: "Questão N" + chip do tipo, enunciado, imagem (miniatura, Trocar, Remover, erro) e projeto (resumo, Trocar, Remover). Até 600 dp, mover e excluir vão para o menu "⋮" (`OverflowMenuButton` aceita `description`). |
