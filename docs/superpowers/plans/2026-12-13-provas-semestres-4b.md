# Etapa 4b: provas cadastradas, semestres e várias provas ao mesmo tempo

> Regras: "Regras de negócio: prova com entrega automática (etapa 4)" no Linear, aprovadas pelo Yuri em 12/12/2026. Este plano só organiza a ordem de implementação.

**Goal:** o professor cadastra semestres e provas, aplica várias provas ao mesmo tempo para grupos diferentes, e o aluno escolhe o semestre ao conectar.

**Fatias (cada uma com TDD, revisão e CI antes do merge):**

1. **Semestres no professor:** cadastro salvo em disco (S1). Testes: criar, renomear, remover, persistir.
2. **Escolha de semestre pelo aluno:** `Hello` passa a carregar o semestre escolhido (S2, S3, S4). Protocolo v5. Testes de codec e de conexão.
3. **Várias provas rodando:** `ExamRegistry` passa a guardar várias provas, cada uma com alvo (todos os livres, semestre, ou computadores escolhidos) e horário próprio (regras 3, 4, 4a a 4c, 6b, 6d). Testes: cada aluno recebe só a sua prova; prorrogar ou encerrar uma não mexe nas outras.
4. **Provas cadastradas:** cadastrar, aplicar várias vezes, editar sem mudar aplicação rodando, duplicar; cada aplicação com pasta própria (P1 a P3, 6c).
5. **Grade e filtros:** uma barra por prova, filtro por prova, semestre no card, troca de semestre por quem não está em prova (S5, regra 10).
6. **Telas e acessibilidade:** telas novas com testes em janela grande e pequena (critério 8).

**Decisões do Yuri:** os casos marcados como "(proposta)" nas regras foram aprovados junto com o documento.

## Regra nova (Yuri, 14/12): responsividade

Todos os componentes e telas precisam ser responsivos. Em cada tela nova da 4b:

- Usar breakpoints compartilhados do `designsystem` (ainda não existem: criar `AcademicBreakpoints` junto da primeira tela que precisar, e usar o mesmo nas seguintes).
- Testar em janela grande e em janela pequena (critério 8 das regras).
- Telas das fatias 4 e 6 seguem o canvas "Playground: fluxos e telas" (ver a thread "Centralizar design do playground").
