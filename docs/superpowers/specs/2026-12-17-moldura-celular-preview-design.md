# Moldura de celular no preview — design

Data: 2026-12-17 · Pedido do Yuri · Tamanho: mudança pequena (design curto)

## Intenção
O painel Preview do aluno passa a mostrar o app dentro do desenho de um celular, para dar
cara de emulador e o aluno sentir que está fazendo um app Android de verdade.

## Objetivos
- Moldura de celular em volta do preview: corpo com cantos arredondados, tela com cantos
  arredondados, câmera "furinho" no topo e barra de status falsa (hora e bateria).
- A tela continua se adaptando ao espaço do painel, como hoje (decisão do Yuri): sem tamanho
  fixo de aparelho, sem escala. O layout do aluno mede o que sobrar dentro da moldura.
- Responsiva: em painel estreito (breakpoints do `designsystem`) a borda e a barra ficam mais
  finas, para não roubar espaço.
- Recolher o painel Preview esconde a moldura junto com o conteúdo.

## Fora do escopo
- Escolher modelo de aparelho, girar para paisagem, botões físicos clicáveis, barra de
  navegação Android, tamanho fixo em dp.
- Mudar as mensagens de "sem preview" (compilando, com erro etc.). Elas seguem sem moldura.

## Anti-objetivos (falharia mesmo funcionando)
- O código do aluno deixar de ser isolado (um crash no preview derrubar o app).
- Cliques, estado ou animação do preview ficarem diferentes de hoje.
- A moldura aparecer em "Salvar como imagem" ou na tela ao vivo do professor.

## Abordagens
1. **Moldura dentro da área isolada do preview (escolhida pelo Yuri).** Componente
   `PhoneFrame` no `designsystem`, usado dentro da composição isolada do
   `IsolatedPreviewHost`; o app do aluno entra no slot da tela. Uma peça só, cantos reais,
   e a camada de captura continua só em volta da tela.
2. Moldura fora, no painel do playground, com quinas "fingidas" dentro da área nativa.
   Descartada: duas metades que precisam casar a cada redimensionamento.
3. Imagem pronta de celular. Descartada: estica mal, e a tela muda de formato o tempo todo.

## Decisões
- `PhoneFrame(time, modifier, content)` (decide sozinho o modo compacto pela própria largura) no `designsystem/components`, com KDoc,
  entra antes no catálogo do canvas "Playground: fluxos e telas" (Sistema → Catálogo) e na
  tela Aluno do preview, com variações por largura.
- Barra de status ocupa altura de verdade (o conteúdo começa abaixo dela), como num celular.
  Hora vem do relógio do computador.
- Cores e medidas da moldura são tokens do `designsystem` (nada de valor solto na tela).
- A captura (`GraphicsLayer`) continua envolvendo só o conteúdo do aluno: salvar imagem e
  professor ao vivo ficam iguais a hoje.
- Base: `develop` depois do merge back do hotfix "preview visível com painel recolhido"
  (mesma área nativa), para não conflitar.

## Para quem for construir
- Valores exatos de raio, espessura e cor da moldura (desde que venham de tokens).
- Como testar: teste de UI do `PhoneFrame` (slot recebe o espaço interno, modo compacto),
  teste de que a captura não inclui a moldura, capturas de tela em 1280, 720 e 360.
