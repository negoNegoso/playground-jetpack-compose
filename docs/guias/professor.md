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
  aluno. Vira pasta nova no playground, sem sobrescrever nada.
- **Aviso para a turma…**: mensagem em destaque nos playgrounds.
- **Mão levantada**: o card fica amarelo, por ordem de chegada. *Atender*
  abaixa a mão nos dois lados.

## 5. Aplicar prova

- **Prova com horário…** ou **Prova sem horário…**: escolha título e pasta
  do enunciado. O enunciado chega aos alunos sozinho.
- Durante a prova, a barra mostra o tempo e a contagem de entregas. *+5 min*
  prorroga; *Encerrar prova* termina na hora.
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
