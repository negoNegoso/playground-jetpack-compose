# Recolher painéis no app do aluno (rascunho para aprovação)

## Intenção
O aluno precisa ganhar espaço na tela quando quiser: esconder o Preview, o painel de Problemas e o de Arquivos, e reabri-los depois. Hoje a tela tem três colunas fixas (Arquivos 260 dp, Editor, Preview) e o Problemas fica preso embaixo do editor com 160 dp.

## O que existe hoje (verificado no código)
- `PlaygroundScreen`: colunas Arquivos (`FileTreePanel`, card de 260 dp), editor (`EditorColumn`: abas + `CodeEditor`) e Preview (`PreviewPane`). O Problemas é `DiagnosticsPanel` com altura fixa de 160 dp dentro da coluna do editor.
- Não existe painel "Conteúdo" no app do aluno. O enunciado do professor vira uma pasta de arquivos, não um painel. Por isso o "Conteúdo" ainda não tem uma leitura clara (ver a pergunta abaixo).
- `PanelHeader` (designsystem) já tem espaço à direita para ações: é onde entra o botão de recolher.

## Metas
- Preview, Problemas e Arquivos podem ser recolhidos e reabertos com um clique no cabeçalho.
- Painel recolhido vira uma faixa fina com o título e o botão de reabrir; nada some sem rastro.
- Responsivo: em janela estreita (Compact, até 600 dp) o Preview e o Arquivos começam recolhidos; em janela grande começam abertos.
- Componente novo `CollapsiblePanel` no designsystem (espelha o catálogo), usado pelas três telas.

## Não-metas
- Não mexer no fluxo de prova, na cola bloqueada ou no monitoramento da turma.
- Não criar tela de configurações nova.

## Abordagens
1. **Botão em cada cabeçalho (recomendada).** Chevron no `PanelHeader` de cada painel. Recolhido: faixa de 44 dp com o título na vertical e o botão de reabrir. Simples, o aluno vê o que está escondido.
2. **Menu "Painéis" na barra superior.** Caixas de marcar para mostrar/esconder cada painel. Menos cliques na tela, mas o controle fica longe do painel e some do campo de visão.
3. **Os dois juntos.** Mais completo, mais código para pouco ganho nesta fatia.

## Partes do desenho
- `CollapsiblePanel(title, expanded, onToggle, content)` no designsystem: quando aberto mostra o conteúdo; quando fechado mostra a faixa.
- Estado de "aberto/fechado" fica no `PlaygroundViewModel` (um valor por painel), para o `PlaygroundScreen` continuar sem estado próprio.
- Breakpoints: `AcademicBreakpoints.widthClassOf` decide o estado inicial em Compact.
- Editor ("Conteúdo"): também recolhível, por decisão do Yuri (2026-12-15).
- Regra: não é permitido recolher todos os painéis. Ao recolher o último aberto, o app mantém o último painel aberto (ou reabre o editor).

## O que fica para o construtor
- Persistir a escolha entre aberturas do app (fora desta fatia, a menos que Yuri peça).
- Atualizar o canvas "Playground: fluxos e telas" com as variações recolhido/aberto por largura, antes do código.

## Decisões
- "Conteúdo" = editor de código (escolha do Yuri, 2026-12-15). Ele também pode ser recolhido.
- Abordagem: chevron em cada cabeçalho (abordagem 1), recomendada e seguida.
