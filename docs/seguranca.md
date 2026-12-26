# Segurança

Como os apps se protegem, o que é de propósito e o que fazer com a chave de assinatura.

## Modelo de confiança

- **Rede da aula.** Não há login (regra do produto): o aluno é identificado pelo nome do computador
  e o professor é quem responde à descoberta na rede. Por isso tudo que chega pela rede é tratado
  como vindo de qualquer máquina:
  - enunciados, provas e imagens passam pelas regras de `classroom/protocol` (caminhos, extensões,
    tamanhos) antes de chegar perto do disco;
  - cada linha da conexão tem teto de tamanho e o professor tem teto de conexões abertas, no total
    e por endereço (`ConnectionLimiter`);
  - **atualização** só é instalada se a entrada do `atualizacao.json` tiver a assinatura oficial
    (abaixo), venha ela da internet ou do professor.
- **Modo prova** sempre ligado: colar só funciona com texto copiado dentro do próprio playground.
  Ele não impede o aluno de usar outros programas do computador; isso fica com a sala (ex.: bloqueio
  da rede de internet durante a prova).
- **Limites conhecidos, por decisão do produto:** sem login, uma máquina da rede pode se apresentar
  com o nome de outro computador ou como professor. Quando há mais de um professor na rede, o aluno
  escolhe numa lista. Se isso um dia precisar mudar, é mudança de protocolo (versão maior).

## Assinatura das atualizações

O CI assina cada instalador do `atualizacao.json` com uma chave Ed25519
(`.github/scripts/manifesto.py`). O app confere com a chave pública que fica no código
(`UpdateSignature.OFFICIAL_PUBLIC_KEY`, módulo `updater`). O texto assinado junta versão, nome,
SHA-256 e tamanho, então um instalador antigo não passa por versão nova.

- A chave privada fica **só** no segredo `UPDATE_SIGNING_KEY` do GitHub (Settings > Secrets and
  variables > Actions) e numa cópia de segurança do Yuri. Nunca no repositório.
- Sem o segredo, o job `release` falha de propósito: uma release sem assinatura seria recusada pelos
  apps instalados. As versões de teste dos PRs são assinadas quando o segredo existe.
- O app do professor só guarda para a aula instaladores com assinatura válida.

### Gerar ou trocar a chave

```bash
./gradlew :updater:gerarChaveDeAssinatura -Psaida="$HOME/.playground-chave-atualizacao.txt"
gh secret set UPDATE_SIGNING_KEY --repo negoNegoso/playground-jetpack-compose < "$HOME/.playground-chave-atualizacao.txt"
```

O comando mostra `CHAVE_PUBLICA=...`: ela vai para `OFFICIAL_PUBLIC_KEY`.

**Trocar a chave quebra a atualização automática** de quem já tem o app: a versão instalada só
aceita a chave antiga. Por isso, guarde a privada em lugar seguro. Se ela vazar ou se perder, gere
outra, publique uma versão com a pública nova e avise que essa versão precisa ser instalada à mão
uma vez.

## Dados no computador

| Onde | O quê |
|---|---|
| `~/.compose-playground/` (aluno) | Projetos, pastas das provas, entregas pendentes, registro de erros. |
| `~/.playground-professor/entregas-provas/` | Entregas recebidas, uma pasta por prova e aluno. |
| `~/.playground-professor/provas-em-andamento/` | Provas abertas, para continuar se o app fechar ou cair (últimas 24 h). |
