# Etapa 3: código ao vivo (design)

Aprovado pelo Yuri em 12/12/2026 ("faz"), a partir da proposta enviada na thread.

## Intenção

O professor quer acompanhar de perto o que cada aluno está escrevendo, sem sair da
mesa: na aula, para ajudar quem travou; na prova, para ver quem está perdido.
Hoje o card do aluno só mostra o estado da compilação (compilou, quantos erros,
projeto aberto). O código e o preview não saem do computador do aluno.

## O que o professor vê

1. **Miniatura no card.** Cada card da grade ganha uma miniatura do preview do
   aluno, uma foto da tela dele atualizada a cada poucos segundos.
2. **Tela do aluno.** Clicar no card abre uma tela com três partes:
   - o código, só leitura, com uma aba por arquivo `.kt` do projeto aberto, na aba
     que o aluno está editando;
   - os problemas do compilador (erro/aviso, arquivo, linha, mensagem);
   - o preview em tamanho maior (a mesma foto da miniatura, de até 640 px, mostrada maior).
   Um botão "Voltar" retorna à grade. Os dados continuam atualizando com a tela aberta.

```
┌─ LAB2-PC07 · aluno · v1.0.22 ─────────────────────── [Voltar] ┐
│ [Main.kt] [Tela.kt]          │  Preview (há 3 s)              │
│  1 @Composable               │  ┌──────────────────────┐      │
│  2 fun App() {               │  │   foto do preview    │      │
│  ...                         │  └──────────────────────┘      │
│                              │  Problemas (2)                 │
│                              │  ● Main.kt:4 Unresolved ref... │
└──────────────────────────────┴────────────────────────────────┘
```

## Regras

- **Só com aviso ligado.** O aluno envia código e preview apenas enquanto o
  "Professor acompanhando" está ligado (ele sabe que está sendo visto). Se o
  professor desligar o aviso, o envio para e o card mostra "Acompanhamento
  desligado" no lugar da miniatura.
- **Só o projeto aberto**, nunca a pasta inteira do aluno: os arquivos `.kt` do
  projeto da aba ativa (o mesmo conjunto que o playground compila).
- **Sua regra continua valendo:** nada disso pode travar ou fechar o playground do
  aluno. Falha na captura, na rede ou no envio é ignorada; o playground segue
  normal, com o modo prova ligado.
- O aluno não ganha botão para desligar o envio (o aluno não pode se desconectar,
  decisão da etapa 1).

## Objetivos, não-objetivos e anti-objetivos

- Objetivo: o professor enxergar código, erros e preview de qualquer aluno com
  atraso de poucos segundos.
- Não-objetivo: interagir com o preview do aluno (clicar), editar o código do
  aluno, histórico/replay, gravar em disco no professor.
- Anti-objetivo: deixar o playground do aluno lento, travar a tela do professor
  com 40 alunos, ou mandar dados quando o aviso está desligado.

## Restrições

- Rede local, sem internet; cabo e Wi-Fi misturados; até ~40 alunos.
- Protocolo atual: linhas JSON sobre TCP, limite de 1 milhão de caracteres por
  linha (ClassroomProtocol.MAX_MESSAGE_CHARS). Muda de versão (v2 → v3): alunos e
  professor antigos recebem a oferta de atualização, como na etapa 2.
- O preview do aluno roda numa composição separada (IsolatedPreviewHost, um
  ComposePanel próprio). A foto tem de vir de dentro dessa composição.
- O teacher não tem o compilador; não deve ganhar (instalador maior, CPU).

## Abordagens consideradas

1. **Foto do preview tirada no aluno (escolhida).** O aluno grava o desenho do
   preview numa GraphicsLayer do Compose e, a cada poucos segundos, converte em
   PNG reduzido e manda. O professor só mostra a imagem. Barato para o professor,
   mostra exatamente o que o aluno vê (inclusive estado depois de cliques), sem
   pedir permissão de gravação de tela ao sistema.
2. **Professor compila o código do aluno.** Preview clicável no professor, mas
   precisa do compilador no app do professor e compilar 40 alunos pesa; o estado
   não bate com o do aluno.
3. **Captura de tela do sistema (java.awt.Robot).** No Mac pede permissão de
   gravação de tela ao aluno e pega o que estiver por cima da janela.

## Como funciona (decidido)

- **Mensagens novas (aluno → professor):**
  - `LiveCode(project, activeFile, files: Map<String,String>, diagnostics)`: enviado
    alguns segundos depois da última mudança no código ou nos problemas (debounce
    de ~2 s), só se mudou. Respeita os limites do enunciado (50 arquivos, 500 mil
    caracteres); acima disso manda só o arquivo ativo.
  - `PreviewFrame(pngBase64, width, height)`: a cada ~3 s, só se a imagem mudou.
    Miniatura de até 640 px de largura (o card reduz mais), PNG, bem abaixo do
    limite da linha.
  - `LiveStopped`: só quando o aviso é desligado; o professor limpa código, problemas
    e foto e mostra "Acompanhamento desligado".
  - Sem preview (erro de compilação, erro ao rodar, nenhum arquivo aberto): o aluno
    não manda foto nova, e o professor mantém a última foto com a marca "último
    preview que funcionou", ao lado dos erros (é justamente o caso "aluno travou").
  - O protocolo continua num sentido só (aluno → professor): não há pedido do
    professor para mandar foto maior.
- **Professor:** um registro novo guarda, por computador, o último código,
  problemas e foto (só em memória). A grade mostra a miniatura; a tela do aluno
  lê o mesmo registro. Ao aluno sair da rede, o último estado fica visível com o
  aviso de "saiu da rede".
- **Aluno:** um "publicador" no ClassroomController observa o estado do
  playground e o "Professor acompanhando"; a captura do preview fica num
  componente da camada de UI que entrega a foto para o publicador.

## Decisões de quem escreveu (revisão do leitor)

- Foto única de até 640 px, a tela do aluno só mostra maior (decisão minha: mantém o protocolo num sentido só).
- Última foto fica visível quando o aluno está com erro (decisão minha: é o caso que mais interessa ao professor).

## Fica para quem implementar

- Nomes de classes/arquivos, intervalos exatos (2 s / 3 s são o ponto de partida),
  tamanho da miniatura, como comparar imagens (hash dos bytes serve).
- Componentização da tela do aluno no professor (seguir o padrão de componentes
  pequenos e interfaces de ações das etapas anteriores).
