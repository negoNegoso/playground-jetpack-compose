# Desempenho com a turma cheia (PES-12)

Como medir o uso de CPU do playground do aluno e a repintura da tela do professor com
40 alunos conectados, o que já é medido automaticamente e o roteiro para a máquina real.

## O que os testes medem (rodam no CI)

| Teste | O que mede | Resultado (nuvem, 4 núcleos) |
|---|---|---|
| `teacher` · `StudentGridRepaintTest` | Cards recompostos na grade quando chegam 10 fotos, cada uma de um aluno, com 40 alunos | **10** (antes da correção: 120, todos os cards visíveis a cada foto) |
| `teacher` · `TeacherLoadTest` | CPU do processo com 40 alunos reais pela rede mandando foto nova a cada 1 s (3x o ritmo real) e o ViewModel montando os cards | ~50% de **um** núcleo, já contando os 40 clientes simulados; 400 fotos viram ~55 estados de tela (lotes) |
| `app` · `ChangedFrameEncoderTest` | Custo da foto do preview no aluno: codificar o PNG x pular quando o preview não mudou | ~10 ms para codificar, ~4 ms para pular (preview 1280x800, a cada 3 s: menos de 0,5% de um núcleo) |
| `classroom` · `LiveClassroomLoadTest` | 40 alunos com código e foto chegam inteiros ao professor (PES-11) | 40 online, 40 com foto |

Os números aparecem na saída dos testes (linhas `REPINTURA`, `CARGA_PROFESSOR`, `CPU_ALUNO`, `CARGA`).

## O que foi corrigido

- **Repintura do professor:** cada card recebia um objeto de ações novo a cada recomposição,
  então qualquer foto de qualquer aluno redesenhava todos os cards da tela. Agora a grade guarda
  um objeto de ações por card (`StudentGrid`, padrão Proxy) que resolve o aluno na hora do clique;
  só o card que mudou é redesenhado.
- **CPU do aluno:** a foto do preview era codificada em PNG a cada 3 s mesmo com o preview
  parado. `ChangedFrameEncoder` compara os pixels já reduzidos e só codifica quando mudou.

## Roteiro na máquina real (professor)

Precisa de duas máquinas na mesma rede (ou uma só, usando `127.0.0.1`).

1. Na máquina do professor, abra o **Playground Professor** instalado e anote o endereço
   mostrado no painel de conexão (ex.: `192.168.0.10`). Deixe o aviso "Professor acompanhando"
   ligado e a janela maximizada (o pior caso: todos os cards na tela).
2. Em outra máquina (ou na mesma), no clone do repositório, rode a turma simulada:

   ```bash
   ./gradlew :classroom:simularTurma -Pprofessor=192.168.0.10 -Palunos=40 -Pminutos=5
   ```

   Os 40 alunos (`PC-01` a `PC-40`) aparecem na grade e mandam foto nova a cada 3 s.
   Para estressar mais, use `-PintervaloMs=1000`.
3. Durante os 5 minutos, observe o processo do Playground Professor:
   - **macOS:** Monitor de Atividade > CPU (coluna "% CPU" do PlaygroundProfessor).
   - **Windows:** Gerenciador de Tarefas > Detalhes (coluna CPU do PlaygroundProfessor.exe).
   - **Linux:** `top -p $(pgrep -f PlaygroundProfessor)`.
4. Anote: CPU média, picos, se a rolagem da grade e a abertura de um aluno continuam fluidas.

**Esperado:** CPU média abaixo de 25% de um núcleo com foto a cada 3 s; nenhum travamento
ao rolar a grade. Se passar disso, registre a máquina (processador, memória, sistema) e os números.

## Roteiro na máquina real (aluno)

1. Num computador de aluno, abra o playground instalado, conecte ao professor e deixe um
   exemplo com animação no preview (ex.: o exemplo de navegação).
2. Observe a CPU do processo do playground (mesmas ferramentas do passo 3 acima) por 2 minutos
   com o preview **parado** e por 2 minutos **interagindo** (clicando, digitando código).
3. **Esperado:** com o preview parado, a CPU volta perto de zero entre as fotos; a foto do
   preview não deve aparecer como pico perceptível a cada 3 s.
