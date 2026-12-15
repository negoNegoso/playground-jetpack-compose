# Recolher painéis no app do aluno

## Intenção
O aluno precisa ganhar espaço na tela quando quiser: esconder o Preview, o painel de Problemas e o de Arquivos, e reabri-los depois. Hoje a tela tem três colunas fixas (Arquivos 260 dp, Editor, Preview) e o Problemas fica preso embaixo do editor com 160 dp.

## O que existe hoje (verificado no código)
- `PlaygroundScreen`: colunas Arquivos (`FileTreePanel`, card de 260 dp), editor (`EditorColumn`: abas + `CodeEditor`) e Preview (`PreviewPane`). O Problemas é `DiagnosticsPanel` com altura fixa de 160 dp dentro da coluna do editor.
- Não existe painel "Conteúdo" no app do aluno. O enunciado do professor vira uma pasta de arquivos, não um painel. Por isso o "Conteúdo" ainda não tem uma leitura clara (ver a pergunta abaixo).
- `PanelHeader` (designsystem) já tem espaço à direita para ações: é onde entra o botão de recolher.

## Metas
- Preview, Problemas e Arquivos podem ser recolhidos e reabertos com um clique no cabeçalho.
- Painel recolhido vira uma faixa fina com o título e o botão de reabrir; nada some sem rastro.
- Responsivo: em janela estreita (Compact, até 600 dp) Preview e Arquivos começam recolhidos; em janela média (Medium) só Arquivos; em janela grande tudo aberto. Ao mudar de faixa de largura, o layout volta ao padrão da faixa.
- Componente novo `CollapsiblePanel` no designsystem (espelha o catálogo), usado pelos quatro painéis.

## Não-metas
- Não mexer no fluxo de prova, na cola bloqueada ou no monitoramento da turma.
- Não criar tela de configurações nova.

## Abordagens
1. **Botão em cada cabeçalho (recomendada).** Chevron no `PanelHeader` de cada painel. Recolhido: faixa de 44 dp com o título na vertical e o botão de reabrir. Simples, o aluno vê o que está escondido.
2. **Menu "Painéis" na barra superior.** Caixas de marcar para mostrar/esconder cada painel. Menos cliques na tela, mas o controle fica longe do painel e some do campo de visão.
3. **Os dois juntos.** Mais completo, mais código para pouco ganho nesta fatia.

## Partes do desenho
- `CollapsiblePanel(title, expanded, onToggle, modifier, edge, trailing, content)` no designsystem: aberto, card com cabeçalho e botão com seta; fechado, faixa de 44 dp. `CollapseEdge` (Start, End, Bottom) define a seta e se a faixa é vertical ou horizontal.
- Estado de "aberto/fechado" (`PanelLayout`, lógica pura testada) fica na própria tela, em `StudioPanelsState` (também testado), porque é só visual e depende da largura da janela. Decisão de implementação: mudou em relação ao rascunho, que previa o ViewModel.
- Problemas fica embaixo de toda a área de trabalho (antes só embaixo do editor), para poder recolher o editor sem esconder os erros.
- Ir ao código reabre o editor no mesmo clique (`EditorRevealingActions`, decorador testado): clicar num erro com arquivo e linha, num arquivo da árvore (pasta não), criar arquivo e escolher exemplo. A ida à linha vale uma vez e só para o arquivo dela: trocar de aba ou reabrir o editor não a repete.
- Só Arquivos aberto em cima: ele ocupa a largura toda.
- Breakpoints: `AcademicBreakpoints.widthClassOf` decide o estado inicial (Compact e Medium). Ao cruzar uma faixa, o layout volta ao padrão dela (regra simples e previsível; as escolhas do aluno valem dentro da faixa).
- Editor ("Conteúdo"): também recolhível, por decisão do Yuri (2026-12-15).
- Regra: não é permitido recolher todos os painéis. Ao recolher o último aberto, o app mantém o último painel aberto (ou reabre o editor).

## Limites conhecidos
- Preview recolhido não manda foto nova ao professor: ele vê o último preview, como já acontece quando o código tem erro. O código continua indo ao vivo.
- Erro de um arquivo apagado ou renomeado depois da compilação ainda reabre o editor, sem ir a lugar nenhum (some na próxima compilação).
- Reabrir o Preview reinicia o app do aluno (como numa recompilação). Reabrir o editor pelo botão volta a rolagem ao topo.

## O que fica para o construtor
- Persistir a escolha entre aberturas do app (fora desta fatia, a menos que Yuri peça).
- Atualizar o canvas "Playground: fluxos e telas" com as variações recolhido/aberto por largura, antes do código.

## Decisões
- "Conteúdo" = editor de código (escolha do Yuri, 2026-12-15). Ele também pode ser recolhido.
- Abordagem: chevron em cada cabeçalho (abordagem 1), recomendada e seguida.
