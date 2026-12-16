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
3. Depois de uma pausa na digitação, o preview aparece ao lado. Clique,
   estado e animação funcionam.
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

- Só é possível colar o que foi copiado **dentro** do playground. Texto de
  navegador ou de outros programas é bloqueado, com aviso.
- **Exportar** salva o arquivo aberto, o projeto atual (.zip) ou tudo (.zip).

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
- **Entregar agora** envia antes do fim. No fim, a entrega é automática.
- Você recebe um comprovante: "Entregue às HH:MM · código XXXXXX".
- Sem rede no fim, a entrega fica pendente e é reenviada sozinha quando a
  conexão voltar.

## 6. Atualizações

Quando houver versão nova, aparece no rodapé "Versão X pronta". Use
*Atualizar e reiniciar* ou feche o app para instalar. No Linux o app mostra o
comando `apt` para rodar.
