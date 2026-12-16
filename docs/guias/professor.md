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
- **Provas cadastradas**: *Nova prova* pede título, duração (ou sem horário)
  e a pasta do enunciado. *Editar* e *Duplicar* reaproveitam a prova.
- **Aplicar** pergunta para quem vai a prova:
  - *Todos os alunos livres*: quem não está em outra prova;
  - *Semestre X*: quem escolheu esse semestre, inclusive quem conectar depois;
  - *Escolher computadores…*: marque os computadores conectados. Quem já
    está em outra prova aparece, mas não pode ser marcado.
- Várias provas podem rodar ao mesmo tempo, uma barra para cada. Cada
  computador fica em uma prova por vez. O filtro acima da grade mostra só os
  alunos de uma prova.
- Na barra da prova, *+5 min* prorroga e *Encerrar prova* termina na hora.
- As entregas ficam em `<pasta de entregas>/<prova>/<computador>/`, com
  `entrega.json` (horário, código do comprovante, arquivos).
- Aluno sem rede no fim entrega assim que reconectar; o código do comprovante
  confere com o que ele recebeu.

## 6. Atualizar os playgrounds da sala

1. Em casa, com internet: *Baixar da internet* (ou *Importar pasta…* com os
   arquivos de uma release).
2. Na aula, cada playground com versão mais antiga que se conecta baixa a
   versão nova da sua máquina.
3. Playgrounds com protocolo antigo são recusados com aviso para atualizar.

## Regras fixas

- Modo prova sempre ligado nos alunos; não há senha para desligar.
- Se a rede ou a configuração da aula falhar, o playground do aluno abre
  normalmente com o modo prova ativo.
- O aluno não tem botão para desconectar.
