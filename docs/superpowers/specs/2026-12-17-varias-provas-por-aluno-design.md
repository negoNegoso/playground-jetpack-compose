# Várias provas por aluno ao mesmo tempo — design

Data: 2026-12-17 · Pedido do Yuri ("preciso que os alunos possam fazer uma ou n provas ao mesmo
tempo") · Tamanho: projeto (protocolo, professor e aluno) · Modo autônomo: decisões abaixo
tomadas pela thread e registradas aqui.

## Intenção
Hoje o professor já aplica várias provas ao mesmo tempo, mas cada computador fica em uma só
(regra 4a): quem está numa prova sai do alvo da outra. O Yuri precisa que o mesmo aluno receba
e faça 1 ou N provas ao mesmo tempo. Caso real: LDDM e PDMII de 2026-2, com práticas
complementares, aplicadas na mesma aula para a mesma turma.

## Objetivos
- Um computador pode estar em várias provas abertas ao mesmo tempo. Cada prova continua
  independente: suas questões, suas pastas, seu horário, sua prorrogação, seu fim, sua entrega
  automática, seu comprovante e "Entregar agora".
- O aluno troca de prova num seletor na faixa da prova; o painel Prova mostra as questões da
  prova escolhida. Funciona em janela grande e pequena (1280, 720, 360).
- O professor aplica uma prova a quem já está em outra (o diálogo deixa de bloquear "ocupado"
  e só informa em que prova o computador já está).
- Uma prova com uma só prova aberta fica igual a hoje.

## Fora do escopo
- Nota ou correção no app; mudar o editor de questões; limite de provas por aluno.
- Mostrar duas provas lado a lado no aluno.

## Anti-objetivos (falharia mesmo funcionando)
- Resposta de uma prova ir parar na entrega da outra.
- Uma prova nova roubar a tela do aluno no meio de uma resposta.
- Aluno com app antigo conectar e perder uma das provas sem aviso.
- O mesmo aluno receber a mesma prova duas vezes (clique duplo em "Aplicar").

## Abordagens
1. **Uma faixa com seletor de provas (escolhida).** A faixa vermelha ganha uma linha de abas,
   uma por prova (título e tempo de cada uma). A faixa e o painel Prova mostram a prova
   escolhida. Escala para N provas e cabe em 360 dp (abas roláveis).
2. Uma faixa por prova, empilhadas. Descartada: com 2 provas em 360 dp a faixa compacta tem
   duas linhas cada, e o editor perde ~25% da altura; não escala para N.
3. Um painel Prova por prova (Prova LDDM, Prova PDMII). Descartada: multiplica painéis
   recolhíveis e quebra o layout por largura (abas Prova/Editor/Preview em 360).

## Decisões
- **Protocolo v7 (versão maior: v3.0.0).** As mensagens já levam `examId`; o que muda é o
  significado (vários `ExamStarted` ao mesmo tempo). Um aluno v6 trataria o segundo como troca
  de prova e perderia a primeira, então v6 é recusado com o aviso de atualizar (regra do
  projeto), e o professor oferece a atualização pela rede como hoje.
- **Professor (`ExamRegistry`).** `assigned` vira computador → conjunto de provas. `claim`
  devolve todas as provas abertas do alvo do computador em que ele ainda não está. `busy` sai;
  entra `examsOf(computador)` (provas abertas de cada um) para o diálogo e para a troca de
  semestre. Alvo "Computadores" deixa de tirar quem está em outra prova.
- **Mesma prova duas vezes.** Um computador nunca entra em duas provas abertas com o mesmo
  título: `claim` pula a prova repetida e o alvo "Computadores" tira quem já está numa prova
  aberta com o mesmo título; se ninguém sobrar, `start` recusa. Aplicar LDDM ao semestre A e
  depois ao B continua possível (computadores diferentes).
- **"Todos os alunos livres" vira "Todos os conectados".** Não existe mais aluno ocupado.
- **Troca de semestre (S5)** continua recusada para quem está em qualquer prova aberta.
- **Reconexão.** O professor manda de novo cada prova aberta do aluno e, para cada prova
  encerrada dele ainda sem entrega no prazo, o `ExamEnded` (entrega atrasada por rede).
- **Aluno (`ExamTracker`).** Passa a guardar uma lista de provas (`views`), em ordem de início.
  Prazo das imagens, prorrogação, fim local, recusa e comprovante são por prova. Uma prova
  encerrada e com comprovante sai da lista quando outra prova começa (como hoje a prova nova
  substituía a velha).
- **Prova escolhida.** A primeira prova é escolhida sozinha. Prova nova não rouba a escolha:
  aparece como aba nova com um ponto de "nova" até o aluno abrir. Se a prova escolhida sai da
  lista, a primeira restante é escolhida.
- **Componente novo no `designsystem`: `ExamSwitcher`** (+ `ExamSwitcherUiState`), abas
  roláveis dentro da faixa: título, tempo curto ("42:17", "Sem horário", "Entregue",
  "Encerrada") e ponto de nova. Só aparece com 2 ou mais provas. A `ExamBand` segue igual e
  recebe o estado da prova escolhida. Entra antes no catálogo do canvas.
- **Painel Prova** mostra o título da prova no cabeçalho quando há mais de uma ("Prova · LDDM").
- **Entregas no professor**: cada prova já grava numa pasta própria; nada muda.
- **Grade do professor**: o filtro por prova usa `examsOf`; o card não muda.

## Para quem for construir
- Fatias sugeridas: (1) registro e servidor do professor, (2) cliente e rastreador do aluno,
  (3) `ExamSwitcher` no designsystem e tela do aluno, (4) diálogo "Aplicar" e textos do
  professor, (5) protocolo v7, docs e regressivo.
- Testes: unitários do `ExamRegistry` (claim múltiplo, título repetido, reconexão), do
  `ExamTracker` (duas provas, mensagens trocadas de prova, saída da encerrada), teste de
  servidor+cliente com duas provas e entregas separadas, teste de UI do `ExamSwitcher` em 360 e
  1280, capturas 1280/720/360.
