# Guia do aluno

Como instalar e usar o **Compose Playground** nas aulas e provas.

## 1. Instalar

Baixe o instalador do seu sistema (o professor também pode distribuir pela
rede da aula):

| Sistema | Arquivo |
|---|---|
| Windows | [ComposePlayground-windows.msi](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-windows.msi) |
| Linux (Debian/Ubuntu) | [ComposePlayground-linux.deb](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-linux.deb) |
| macOS Apple Silicon (M1 em diante) | [ComposePlayground-macos-apple-silicon.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-macos-apple-silicon.dmg) |
| macOS Intel | [ComposePlayground-macos-intel.dmg](https://github.com/negoNegoso/playground-jetpack-compose/releases/latest/download/ComposePlayground-macos-intel.dmg) |

Os instaladores não são assinados, então o sistema avisa na primeira vez:

- **Windows:** em "O Windows protegeu o computador", clique em
  *Mais informações* > *Executar assim mesmo*. Não precisa de administrador.
- **macOS:** arraste o app para *Aplicativos*. Na primeira vez, clique com o
  botão direito > *Abrir* > *Abrir*. Se aparecer "está danificado", rode no
  Terminal: `xattr -dr com.apple.quarantine /Applications/ComposePlayground.app`.
- **Linux:** `sudo apt install ./ComposePlayground-linux.deb`. O app fica no
  menu em *Desenvolvimento*.

Não é preciso instalar Java nem ter internet: tudo vai embutido.

## 2. Escrever e ver o preview

1. Seus arquivos ficam em `~/ComposePlayground` (pasta pessoal). Cada pasta
   de primeiro nível é um projeto.
2. Escreva `@Composable fun App()` em qualquer arquivo `.kt` do projeto.
3. Depois de uma pausa na digitação, o preview aparece ao lado, dentro de
   uma moldura de celular (com barra de status e hora), como num emulador.
   A tela acompanha o tamanho do painel. Clique, estado e animação funcionam.
4. Erros de compilação aparecem no painel de problemas; clique num erro para
   ir à linha.
5. O menu **Exemplos** traz códigos prontos para estudar.

Projetos podem ter vários arquivos e pastas: todos os `.kt` do projeto
compilam juntos.

**Bibliotecas:** Compose, Material 3, Navigation (inclusive rotas tipadas com
`@Serializable`), ViewModel, Coroutines, Serialization e Datetime já vêm
incluídas. Para usar os ícones do Material, abra **Bibliotecas** na barra do
topo e clique em **Adicionar** (ou escreva no `build.gradle.kts` do projeto
`implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")`).
Só funcionam as bibliotecas que vêm com o playground; nada é baixado.

## 3. Modo prova (sempre ligado)

- Só é possível colar o que foi copiado **dentro** do playground, no editor e
  na caixa de resposta da prova. Texto de navegador ou de outros programas é
  bloqueado, com aviso.
- **Exportar** salva o arquivo aberto, o projeto atual (.zip) ou tudo (.zip).
- **Salvar como imagem** (na barra do Preview) grava o preview atual como PNG,
  em tamanho real, só a tela, sem a moldura. O botão só funciona depois que o código tem um preview.

## 4. Na aula

- O playground encontra o professor sozinho na rede. Se não encontrar, use
  **Conectar à aula…** e digite o endereço que aparece na tela do professor.
- Você é identificado pelo nome do computador. Não há login.
- **Levantar a mão** avisa o professor; ele abaixa quando atender.
- Enunciados enviados pelo professor aparecem como pasta nova e só abrem
  quando você clica no arquivo.
- Se a rede cair, o playground continua funcionando normalmente.

## 5. Prova com entrega automática

- Uma faixa mostra o tempo que falta (ou "termina quando o professor
  encerrar").
- O painel **Prova** mostra uma aba por questão ("Questão 1 · Dissertativa",
  "Questão 2 · Prática"). A aba ganha um "✓" quando você já respondeu (escreveu na caixa ou mexeu no projeto).
  Em janela pequena as abas viram uma lista para escolher a questão.
- Cada questão tem o enunciado e, às vezes, uma imagem (um wireframe, por
  exemplo). Clique na imagem para ampliar. Se aparecer "A imagem não chegou.
  Avise o professor.", a prova segue normal: avise o professor.
- **Dissertativa:** escreva na caixa "Sua resposta" (até 20 000 caracteres). O
  texto é salvo sozinho enquanto você digita ("Salvo há 1 s em
  questao-1.md"), então não se perde se o app fechar. Colar de fora é
  bloqueado, como no editor.
- **Prática:** clique no botão da questão (ex.: "Abrir Main.kt") para abrir o
  projeto no editor, com preview. Cada questão prática tem a sua pasta, e o
  que você escrever nela é entregue.
- Pastas da prova na árvore de arquivos: `<prova>/` guarda as respostas
  (`questao-1.md`...) e `<prova>-questao-N/` é o projeto de cada questão
  prática. Os arquivos `questao-N.md` abrem só para leitura no editor: a
  resposta se escreve na caixa do painel. Durante a prova não dá para
  renomear nem apagar essas pastas e arquivos. Ao terminar, todas ficam só
  para leitura.
- Se o app fechar no meio da prova, ao abrir de novo as mesmas pastas voltam,
  com o que você já tinha feito.
- **Entregar agora…** envia antes do fim e vale como entrega final. Antes, o
  app pergunta "Entregar a prova agora?" e mostra quantas questões você
  respondeu; *Voltar* não entrega nada. Depois de entregar, a prova fica só
  para leitura. No fim do horário, a entrega é automática.
  O professor recebe `questao-N.md` das dissertativas e `questao-N/` com os
  arquivos de cada prática.
- Você recebe um comprovante: "Entregue às HH:MM · código XXXXXX".
- **Várias provas ao mesmo tempo:** com duas provas ou mais, aparece uma aba
  por prova acima dos painéis, com o tempo de cada uma. Clique numa aba para
  trocar: o painel **Prova**, a faixa e *Entregar agora* passam a ser dessa
  prova. Uma prova que chega depois não tira você da que está aberta; a aba
  nova ganha um ponto amarelo até você abri-la. Cada prova termina e é
  entregue no seu próprio horário, só com as respostas dela.
- Se a faixa avisar "A questão N é grande demais para a entrega", só parte
  dela foi enviada: reduza o que escreveu e entregue de novo.
- Sem rede no fim, a entrega fica pendente e é reenviada sozinha quando a
  conexão voltar.

## 6. Atualizações

Quando houver versão nova, aparece no rodapé "Versão X pronta". Use
*Atualizar e reiniciar* ou feche o app para instalar. No Linux o app mostra o
comando `apt` para rodar.
