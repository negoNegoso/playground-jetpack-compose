# Prova com questões dissertativas e práticas — design

Data: 2026-12-16. Pedido do Yuri na thread "Montar provas com questões dissertativas e práticas".

## Intenção

Hoje a prova cadastrada no Playground Professor é título + horário + uma pasta de arquivos de texto: o aluno recebe a pasta como projeto e entrega a pasta inteira. Não existe a ideia de questão, e imagem não passa pela rede.

O Yuri quer aplicar na Fatec a prova completa, teoria e prática, num lugar só: uma prova feita de **1 ou 2 questões dissertativas e 1 ou 2 questões práticas**. Cada questão tem enunciado em texto e pode ter:

- uma **imagem** — normalmente o wireframe ou a tela que o aluno usa de base para responder;
- uma **dependência**: um projeto do playground (pasta que o playground abre como projeto) que o aluno recebe como ponto de partida.

O Yuri também quer **criar o wireframe no próprio playground**, desenhando a tela em Compose e usando o preview como imagem.

## Decisões do Yuri

- Composição: 1–2 dissertativas **e** 1–2 práticas (2 a 4 questões; pelo menos uma de cada tipo).
- Dissertativa: o aluno responde numa **caixa de texto na tela da prova**; a resposta vira o arquivo `questao-N.md` na entrega. O professor corrige abrindo a pasta de entregas, como hoje (sem nota dentro do app).
- Abordagem 1 (tela de prova no app do aluno, uma aba por questão), com imagens enviadas em mensagens separadas.
- Wireframe: abordagem A, botão **"Salvar preview como imagem"** no playground; a questão aceita qualquer PNG/JPEG.

## Objetivos

1. Professor cadastra, edita, duplica e aplica provas com questões (mesmas ações de hoje em `ExamTemplateStore`).
2. Aluno vê cada questão numa aba: enunciado, imagem (clica para ampliar), caixa de resposta (dissertativa) ou botão para abrir o projeto (prática).
3. Entrega automática, comprovante, prorrogação, encerramento e reenvio continuam iguais (etapa 4).
4. Playground ganha "Salvar preview como imagem" (PNG em tamanho real).

## Não objetivos

- Corrigir ou dar nota dentro do app do professor.
- Preview interativo da tela esperada no aluno (abordagem B, descartada: o código da tela, que costuma ser a resposta, iria para a máquina do aluno). Pode virar etapa futura só para aula.
- Editor/compilador dentro do app do professor (abordagem C, descartada: instalador bem maior para algo que o botão resolve).
- Questões de múltipla escolha, peso por questão, sorteio de questões.
- Mudar o "enunciado" normal de aula (`Assignment`): continua como está.

## Anti-objetivos (seria falha mesmo funcionando)

- O código de uma tela esperada chegar à máquina do aluno.
- O app do aluno travar ou não abrir porque uma imagem ou questão veio quebrada. Regra fixa: falha de rede ou configuração nunca bloqueia; a prova segue e a aba mostra "A imagem não chegou. Avise o professor."
- Perder a resposta da dissertativa se o app fechar: ela é gravada no disco enquanto o aluno digita.
- Colar de fora do app voltar a funcionar na caixa de texto (modo prova sempre ligado vale para ela também).

## Restrições

- Mensagem de rede até `ClassroomProtocol.MAX_MESSAGE_CHARS` (1 MB). Entrega até `EXAM_MAX_TOTAL_CHARS`.
- Tudo responsivo (360 dp a janela grande), com breakpoints do `designsystem`; componentes novos entram primeiro no catálogo do canvas "Playground: fluxos e telas" e depois no `designsystem`, com os mesmos nomes.
- Mudança de protocolo: `ClassroomProtocol.VERSION` 5 → 6 e release **maior (v2.0.0)**; apps antigos são recusados com aviso para atualizar.
- Gitflow: `feature/*` a partir de `develop`, uma por fatia.

## Abordagens consideradas

| | Abordagem | Troca | Escolha |
|---|---|---|---|
| 1 | Tela de prova no app do aluno, uma aba por questão; imagens em mensagens separadas | Mais tela nova; aluno vê o wireframe ao lado do código | **Escolhida** |
| 2 | Tudo como arquivos na pasta (`questao-1.md`, `wireframe.png`) | Menos UI, mas o aluno alterna entre imagem e código e a resposta vira arquivo no editor | Descartada |
| — | Aumentar o limite de 1 MB e mandar tudo numa mensagem | Mensagem enorme em Wi-Fi ruim | Descartada |

Para o wireframe: **A** (salvar preview como imagem, escolhida), **B** (código + preview interativo no aluno, descartada por vazar a resposta), **C** (editor no app do professor, descartada pelo tamanho).

## Desenho

### Modelo (módulo `classroom`)

```kotlin
@Serializable
sealed interface ExamQuestion {
    val statement: String          // texto do enunciado
    val imageId: String?           // imagem guardada ao lado do cadastro, ou nula
    val project: Map<String, String> // dependência: arquivos do projeto (vazio = sem projeto)
    @SerialName("essay") data class Essay(...) : ExamQuestion
    @SerialName("practical") data class Practical(...) : ExamQuestion
}

data class ExamTemplate(id, title, questions: List<ExamQuestion>, durationMinutes: Int?)
```

- Regra única `ExamQuestionRules` (no `protocol`, usada pelos dois apps): 1–2 de cada tipo; enunciado não vazio, até 10 000 caracteres; projeto passa por `AssignmentRules.sanitize`; projeto de questão prática, se houver, precisa ter ao menos um `.kt`.
- Qualquer questão pode ter imagem e projeto (uma dissertativa pode trazer código para o aluno comentar).
- Limite da prova inteira: enunciados + projetos somam até **300 000 caracteres**, para o `ExamStarted` caber em `MAX_MESSAGE_CHARS` mesmo com o escape do JSON. O editor do professor bloqueia salvar e mostra o erro junto da questão que passou; nada é cortado em silêncio. *(decisão minha)*
- Ordem: a que o professor montou. Numeração "Questão 1..N" na ordem.
- **Imagens** ficam fora do JSON: pasta `imagens/` ao lado do arquivo de provas cadastradas, nome = `<id>.png|jpg`. Só PNG ou JPEG (conferido pelos bytes, não pela extensão), até **500 KB** e até 4096 px de lado. Duplicar prova copia a imagem; remover prova remove só as imagens dela. Ao **aplicar**, as imagens são copiadas para a prova em andamento (como a regra P3 já faz com o resto), então editar ou apagar o cadastro não quebra o reenvio na reconexão. *(decisão minha)*
- **Provas antigas** (formato com `files`): ao ler, viram uma prova com uma questão prática cujo projeto são os arquivos antigos e enunciado "(enunciado na pasta do projeto)". Ficam marcadas como **incompletas** (falta a dissertativa) e o botão "Aplicar" pede para editar antes. Nada é apagado.

### Protocolo (v6)

- `ExamInfo` troca `files` por `questions: List<ExamQuestionInfo>` (tipo, enunciado, projeto, `image: ImageRef?` com id, tamanho em bytes e SHA-256).
- Mensagem nova `TeacherMessage.ExamImage(examId, imageId, base64)`, uma por imagem, enviada logo depois de `ExamStarted` (e de novo na reconexão, como o `ExamStarted` já é).
- Aluno confere tamanho, SHA-256 e se decodifica como PNG/JPEG antes de mostrar; qualquer falha = "A imagem não chegou".
- `ExamSubmission` não muda de forma: continua um mapa de arquivos (ver Entrega).

### App do professor — cadastro

- Diálogo "Nova prova / Editar prova" vira editor de questões: título, horário, lista de questões com "+ Dissertativa" e "+ Prática" (somem ao chegar a 2 do tipo), e por questão: enunciado (texto multilinha), imagem (escolher arquivo, miniatura, remover), projeto (escolher pasta, mostra quantos arquivos, remover), mover para cima/baixo, excluir.
- Erros em texto junto do campo (imagem grande demais: "A imagem tem X KB; o limite é 500 KB. Reduza e tente de novo.").
- **Prévia da prova "como o aluno vê"** *(pedido do Yuri, 16/12)*: ao clicar em "Salvar prova" a prova é salva e abre uma janela própria com a prova inteira como o aluno verá (faixa da prova com o tempo parado, abas de todas as questões, enunciados, imagens ampliáveis, lista de arquivos de cada projeto; caixa de resposta desabilitada), com largura 360/720/1280 para escolher. Ao lado, uma conferência: composição, imagens que abrem, projetos (arquivos e presença de `.kt`) e tamanho. Botões "Está correta" e "Voltar e editar". A mesma prévia abre pelo botão "Ver como o aluno" na lista de provas cadastradas. Usa os mesmos componentes da tela do aluno (`ExamQuestionTabs`, `QuestionStatement`), que por isso vivem no `designsystem`. Compilar o projeto não entra na conferência (o app do professor não tem compilador).
- Lista de provas cadastradas mostra "2 dissertativas · 1 prática" e o aviso de incompleta.
- Janela pequena: questões empilhadas, uma embaixo da outra; campos em coluna única.

### App do aluno — tela da prova

```
[ Questão 1 ] [ Questão 2 ] [ Questão 3 · prática ]
Enunciado em texto...
┌───────────────┐
│  wireframe    │  (clica para ampliar)
└───────────────┘
Dissertativa: [ caixa de texto da resposta ]
Prática: [ Abrir projeto da questão ]  → abre no editor com preview
```

- Painel "Prova" que aparece quando a prova começa e some quando termina; segue o padrão dos painéis recolhíveis. Em janela pequena as abas viram uma lista de seleção. Posição exata do painel é decidida no canvas antes do código.
- Imagem ampliada abre em janela própria (`PlaygroundDialog`), com zoom para caber.
- Caixa de texto da dissertativa: grava `questao-N.md` com espera curta (~500 ms) depois de cada mudança; colar de fora bloqueado pelo mesmo controle do editor.
- **Pastas no workspace** (cada pasta de 1º nível é um projeto que compila sozinho, então duas práticas não podem dividir pasta):
  - `<prova>/` — respostas das dissertativas (`questao-N.md`, só texto, nada compila);
  - `<prova>-questao-N/` — uma pasta por questão com projeto. Nomes seguem `WorkspacePaths.slugOf` e o sufixo `-2` se já existirem.
- Questão prática **sem** projeto ganha mesmo assim sua pasta `<prova>-questao-N/` com um `Main.kt` mínimo que compila, para o aluno ter onde escrever e para a entrega levar o código. *(decisão minha)*
- A pasta `<prova>/` aparece na árvore, mas os `questao-N.md` abrem **só para leitura** no editor: o único lugar de escrever a resposta é a caixa de texto. Evita duas edições do mesmo texto. *(decisão minha)*
- `ClassroomController` passa a guardar, por prova, a lista de pastas (hoje `examFolders` guarda uma) e **grava esse mapa no disco** (dados do app, por `examId`). Se o app do aluno fechar e reabrir durante a prova, o `ExamStarted` da reconexão reaproveita as mesmas pastas e a caixa de texto recarrega de `questao-N.md`; nada é recriado com sufixo `-2`. O que o aluno já editou vale mais que o projeto original do professor. *(decisão minha; hoje uma reabertura cria pasta nova, isso corrige)*
- No fim da prova, todas as pastas da prova ficam travadas (o `lockFolder` de hoje passa a receber a lista).

### Entrega

- Monta o mapa: `questao-N.md` (das dissertativas) + `questao-N/<arquivo>` (de cada pasta de projeto). O professor recebe na pasta de entregas exatamente essa estrutura.
- Resposta dissertativa até 20 000 caracteres por questão; o total continua dentro de `EXAM_MAX_TOTAL_CHARS`.

### Salvar preview como imagem

- Botão na barra do preview: "Salvar como imagem". Escolhe onde salvar (padrão `<arquivo>.png`) e grava o PNG do preview atual em tamanho real (reaproveita a captura de `PreviewFrameEncoder`, sem a redução).
- Funciona em aula e em prova (exportar é permitido).

## Fatias

1. Modelo, regras e cadastro no professor (com imagens e leitura das provas antigas). Testes de regra, store e diálogo em 360 e 1280 dp.
2. Protocolo v6: `ExamInfo` com questões e `ExamImage`; aluno recebe e valida. Testes de ida e volta e de imagem corrompida.
3. Tela da prova no aluno, pastas por questão e entrega montada. Testes de UI e de entrega.
4. "Salvar preview como imagem".
5. Canvas atualizado com o entregue; release **v2.0.0** com teste regressivo.

Antes da fatia 1: desenhar no canvas o editor de questões (professor), a tela da prova (aluno, com variações por largura), o botão de salvar preview e os componentes novos no catálogo.

## Fica com quem constrói

- Nomes exatos das classes de UI e dos componentes novos do `designsystem` (registrar no catálogo do canvas).
- Posição do painel "Prova" e do botão de salvar preview, definidas no canvas.
- Detalhes do envio das imagens (ordem, espera entre elas) desde que respeitem o limite de mensagem.
