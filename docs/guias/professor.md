# Guia do professor

Como instalar e usar o **Playground Professor** na rede da aula, sem
internet.

## 1. Instalar

| Sistema | Arquivo |
|---|---|
| Windows | [PlaygroundProfessor-windows.msi](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-windows.msi) |
| Linux (Debian/Ubuntu) | [PlaygroundProfessor-linux.deb](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-linux.deb) |
| macOS Apple Silicon | [PlaygroundProfessor-macos-apple-silicon.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-macos-apple-silicon.dmg) |
| macOS Intel | [PlaygroundProfessor-macos-intel.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/PlaygroundProfessor-macos-intel.dmg) |

Os avisos de instalador não assinado são os mesmos do
[guia do aluno](aluno.md#1-instalar).

**Firewall:** na primeira abertura o sistema pode pedir para liberar o app na
rede. Libere: só a máquina do professor recebe conexões (portas 47810 UDP,
47811 TCP e 47812 HTTP). As máquinas dos alunos não precisam de nada.

## 2. Ver a turma

- Abra o app. Os playgrounds dos alunos na mesma rede (cabo ou Wi-Fi)
  aparecem sozinhos, um card por computador, com o estado do código.
- Quem sai da rede fica em vermelho com o horário.
- Se algum aluno não aparecer (rede com bolsões), peça para ele usar
  *Conectar à aula…* e digitar um dos endereços do painel de conexão.
  *Atualizar endereços* relê as placas de rede.

## 3. Acompanhar o código

- **Mostrar aviso aos alunos** liga o "Professor acompanhando" na tela deles.
  Com o aviso ligado, cada playground envia o código do projeto aberto, os
  problemas e uma miniatura do preview.
- Clique num card para abrir a tela do aluno: código somente leitura e
  preview maior. *Voltar* retorna à grade.
- Com o aviso desligado, o card mostra "Acompanhamento desligado".

## 4. Interagir com a turma

- **Enviar enunciado…**: um arquivo `.kt` ou uma pasta, para a turma ou um
  aluno. Vira pasta nova no playground, sem sobrescrever nada. Uma pasta com
  `build.gradle.kts` na raiz chega com as bibliotecas já declaradas (ex.:
  ícones do Material). Só valem bibliotecas do catálogo embutido.
- **Aviso para a turma…**: mensagem em destaque nos playgrounds.
- **Mão levantada**: o card fica amarelo, por ordem de chegada. *Atender*
  abaixa a mão nos dois lados.

## 5. Aplicar prova

- **Semestres**: cadastre os semestres (*Novo semestre*, *Renomear*,
  *Remover*). Ao conectar, o aluno escolhe o semestre dele; o botão
  *Semestre* do card troca, se o aluno não estiver em prova.
- **Provas cadastradas**: *Nova prova* abre o editor de questões. Informe o
  nome da prova e a duração (com ou sem horário, de 5 minutos a 6 horas).
  *Editar* e *Duplicar* reaproveitam a prova (a cópia leva as imagens).
  - **Questões:** use *+ Dissertativa* e *+ Prática*. Toda prova tem 1 ou 2 de
    cada tipo (os botões somem ao chegar a 2). Cada questão tem enunciado
    (obrigatório, até 10 000 caracteres), imagem e projeto (opcionais). É
    possível mover para cima e para baixo e excluir. A prática, se tiver
    projeto, precisa de ao menos um `.kt`.
  - **Imagem:** *Escolher imagem…* aceita PNG ou JPEG de até 500 KB e 4096 px
    de lado. Se passar, o editor mostra o tamanho e pede para reduzir.
  - **Projeto:** *Escolher pasta do projeto…* manda a pasta como ponto de
    partida do aluno. Não coloque nela o código da resposta.
  - **Limites:** a prova inteira (enunciados e projetos) vai até 300 mil
    caracteres, e a entrega do aluno até 50 arquivos. Passou, o editor mostra
    o erro junto da questão e não salva.
  - **Wireframe:** monte a tela em Compose no playground, deixe o preview
    aparecer e clique em *Salvar como imagem* (barra do Preview). Escolha
    esse PNG em *Escolher imagem…*. Se passar de 500 KB, reduza a imagem e
    escolha de novo.
  - **Prévia e conferência:** ao clicar em *Salvar prova*, a prova é salva e
    abre "Prévia da prova · como o aluno vê": faixa, abas, enunciados,
    imagens (clique para ampliar) e lista de arquivos de cada projeto, em
    360, 720 ou 1280 dp. Ao lado, a *Conferência* mostra a composição, se as
    imagens abrem, os projetos (arquivos e `.kt`) e o tamanho. Use *Está
    correta* ou *Voltar e editar*. A mesma prévia abre em *Ver como o aluno*,
    na lista. Ela não compila o projeto.
  - **Provas incompletas:** a lista mostra a composição ("2 dissertativas ·
    1 prática"). Prova antiga (de antes da v2.0.0) vira uma prática com o
    enunciado "(enunciado na pasta do projeto)" e aparece como "Incompleta:
    falta a questão dissertativa". Em vez de *Aplicar…* o botão é *Editar*:
    acrescente a dissertativa e salve.
- **Prova rápida:** *Prova sem horário…* e *Prova com horário…* (no cabeçalho dos computadores)
  mandam uma pasta como prova, sem cadastro. Vira uma questão prática só
  ("Veja os arquivos do projeto."), sem dissertativa.
- **Aplicar** pergunta para quem vai a prova:
  - *Todos os conectados*: todos os computadores conectados, mesmo os que já
    estão em outra prova, e também quem conectar depois;
  - *Semestre X*: quem escolheu esse semestre, inclusive quem conectar depois;
  - *Escolher computadores…*: marque os computadores conectados. Quem já
    está em outra prova mostra "também em: …" e pode ser marcado.
- Várias provas podem rodar ao mesmo tempo, uma barra para cada, e o mesmo
  aluno pode fazer várias delas juntas (ex.: LDDM e PDMII). Cada prova tem
  tempo, questões e entrega próprios. Ninguém entra duas vezes numa prova
  aberta de mesmo nome. O filtro acima da grade mostra só os alunos de uma
  prova. A troca de semestre segue recusada para quem está em prova.
- Na barra da prova, *+5 min* prorroga e *Encerrar prova* termina na hora.
- As entregas ficam em `<pasta de entregas>/<prova>-<id>/<computador>/`, com
  `entrega.json` (horário, código do comprovante, arquivos). Dentro dela, a
  resposta de cada dissertativa é `questao-N.md` e o projeto de cada prática
  é a pasta `questao-N/`. A prova rápida por pasta entrega em `questao-1/`.
  Você corrige abrindo a pasta; não há nota dentro do app.
- Depois do fim, a entrega automática vale como no prazo se chegar em até 60
  segundos. Aluno sem rede no fim entrega assim que reconectar, marcada como
  atrasada por rede (`entrega.json`); ela nunca substitui uma entrega que já
  chegou no prazo. O código do comprovante confere com o que o aluno recebeu.
- Se o app fechar ou cair no meio da prova, abra de novo: as provas das
  últimas 24 horas voltam com o mesmo horário, e os alunos reconectam sozinhos
  e continuam. Fechar (ou atualizar) com prova aberta pede confirmação, porque
  enquanto o app está fechado ninguém recebe o fim da prova nem comprovante.

## 6. Atualizar os playgrounds da sala

1. Em casa, com internet: *Baixar da internet* (ou *Importar pasta…* com os
   arquivos de uma release).
2. Na aula, cada playground com versão mais antiga que se conecta baixa a
   versão nova da sua máquina. Só entram instaladores com a assinatura
   oficial do projeto: uma pasta montada à mão ou alterada é recusada.
3. Playgrounds com protocolo antigo são recusados com aviso para atualizar.
   A v2.0.0 mudou o protocolo (6): alunos na v1.x são recusados e se
   atualizam pela sua máquina. Carregue os instaladores da v2 no Playground
   Professor antes da aula.

## Regras fixas

- Modo prova sempre ligado nos alunos; não há senha para desligar.
- Se a rede ou a configuração da aula falhar, o playground do aluno abre
  normalmente com o modo prova ativo.
- O aluno não tem botão para desconectar.
