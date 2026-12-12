# Etapa 4: prova com entrega automática — desenho

**Fonte das regras:** Linear, "Regras de negócio: prova com entrega automática (etapa 4)" (aprovado pelo Yuri em 12/12/2026) e ticket PES-5. Este documento só organiza as regras em entregas (PRs) e decide o que o código precisa. Quando algo divergir, vale o documento de regras.

## Divisão em PRs

- **4a — prova única:** uma prova por vez na turma, com horário ou sem horário, enunciado automático, avisos de 10 e 1 minuto, prorrogação e encerramento, "Entregar agora", entrega automática no fim com reenvio, comprovante, pasta de entregas no professor, pendência de rede.
- **4b — provas cadastradas e semestres:** cadastro de provas (reaplicáveis, editáveis, duplicáveis), cadastro de semestres, escolha de semestre pelo aluno ao conectar, várias provas ao mesmo tempo, filtro e barra por prova.

4b depende de 4a. Cada PR passa por revisão até limpo e CI verde antes do merge. Cada um exige o "pode" do Yuri.

## Escopo de 4a (regras cobertas)

Regras 2 (só o que já houver da prova), 5, 6, 7, 8, 9, 10 (versão de prova única), 11 a 19, 20 a 24, 21a, e os casos de borda de "Aluno fecha o app", "Professor fecha o app", "Dois computadores com o mesmo nome", "Entrega acima dos limites", "Aluno com versão antiga", "Mensagem falsa de outro computador".

Fora de 4a: regras P1 a P3, S1 a S5, 3 (escolha de grupo), 4, 4a a 4c, casos de semestre errado e "Semestre sem aluno". Esses são de 4b.

## Decisões de desenho (minhas, para revisão)

1. **Relógio:** o professor é a fonte do tempo. Ao conectar e em cada mudança, o professor manda `ExamState(startedAtMillis, endsAtMillis?, serverNowMillis)`. O aluno calcula `restante = endsAt − (serverNow + tempo local decorrido desde o recebimento)`. Não usa o relógio absoluto do aluno.
2. **Cópia da entrega:** a cópia é feita no fim (ou no encerramento) a partir da pasta da prova no aluno, com as mesmas regras de `AssignmentRules` (texto, limites). Fica em disco na pasta da prova do aluno, em modo leitura depois do fim.
3. **Reenvio:** a entrega pendente fica em arquivo (`pending-delivery.json` com código e conteúdo). Reenvia em cada reconexão até receber o comprovante. O professor é idempotente pelo código.
4. **Código do comprovante:** 6 caracteres tirados do SHA-256 do conteúdo ordenado, em base32 sem caracteres ambíguos.
5. **Gravação no professor:** `<pasta de entregas>/<prova>/<computador>/` com `entrega.json` (horário, código, lista de arquivos, flag "chegou depois do fim") e os arquivos. Computador repetido recebe sufixo `-2`, `-3`.
6. **Modelo de prova:** `ExamSession` (id, título, tipo de horário, início, fim ou nulo, estado: aguardando, rodando, encerrada) e `ExamParticipant` (computador, situação: fazendo, entregue, pendente, sem conexão). Fica no `ClassroomServer` atrás de uma fachada, com o mesmo padrão de `LiveWorkRegistry`.
7. **Protocolo:** versão 4. Novas mensagens do professor: `ExamStarted`, `ExamExtended`, `ExamEnded`, `ExamReceipt`. Do aluno: `ExamSubmission` (arquivos) e `ExamSubmissionAck` (confere o código). Mesma regra de linha de 1 milhão de caracteres, com tamanho máximo de entrega abaixo do limite.
8. **Falha nunca trava:** cada gravação e envio tem `runCatching`. Falha de disco vira aviso no professor e entrega pendente no aluno.

## Telas (do design aprovado, no design system Academic Excellence)

- Professor 4a: diálogo "Iniciar prova" (título, pasta do enunciado, com horário ou sem horário, para todos os livres), grade durante a prova (barra com tempo e contagem de entregas; situação em cada card), grade da prova sem horário (tempo de prova e "Encerrar prova"), resumo depois do fim.
- Aluno 4a: faixa da prova (tempo que falta, ou tempo de prova com "termina quando o professor encerrar"), confirmação de "Entregar agora", comprovante "Entregue às HH:MM · código XXXXXX", aviso de entrega pendente.

Telas de semestre e de provas cadastradas ficam para 4b.

## Testes

- Unitários: relógio do aluno a partir do `ExamState`, código do comprovante, regra de sufixo de computador, regras de entrega (limites, arquivos fora), idempotência do reenvio.
- Integração: servidor e cliente em loopback (como `ServerResilienceTest`): início, fim, entrega, reconexão com pendência.
- UI: estados das telas novas em janela grande e pequena (como na etapa 3), com captura.
- Acessibilidade: conteúdo descritivo nas faixas de tempo e no comprovante.
