# Compose Playground

Playground desktop (Windows, Linux e macOS) para escrever e rodar código
Jetpack Compose **offline**, com preview interativo ao lado do editor.
Feito para aulas e provas.

## Como funciona

0. Os arquivos ficam em `~/ComposePlayground`. Cada pasta de primeiro nível é
   um **projeto**; o preview mostra o projeto do arquivo aberto, compilando
   todos os `.kt` dele juntos (subpastas incluídas).
1. O aluno escreve `@Composable fun App()` em qualquer arquivo do projeto.
2. Após uma pausa na digitação, o código é compilado **dentro do próprio app**
   pelo compilador Kotlin embutido com o plugin do Compose (sem internet).
3. As classes geradas são carregadas num `ClassLoader` isolado que compartilha
   o runtime Compose do app, e o resultado é renderizado num painel próprio
   (`ComposePanel`). Clique, estado e animação funcionam normalmente.
4. Se o código do aluno lançar exceção, só o painel de preview cai; o erro
   aparece na tela e o editor continua funcionando.

## Módulos

| Módulo   | Responsabilidade |
|----------|------------------|
| `engine` | Compilação em memória (`SourceCompiler`, `EmbeddedKotlinCompiler`, `ClasspathProvider`). Não depende de UI. |
| `app`    | App Compose Desktop, dividido em pacotes: |
|          | `workspace`: arquivos e pastas (`WorkspaceStore`, `WorkspaceRepository` em disco ou memória, árvore). |
|          | `editor`: abas e destaque de sintaxe. |
|          | `examples`: catálogo de exemplos de aula (todos testados no CI). |
|          | `preview`: ponto de entrada e carregamento das classes compiladas. |
|          | `presentation`: `PlaygroundViewModel` e `PreviewPipeline`. |
|          | `ui`: tela e componentes sem estado próprio. |

## Rodando

```bash
./gradlew :app:run     # abre o playground
./gradlew :app:run -Dplayground.workspace=/outra/pasta   # usa outra pasta de trabalho
./gradlew test         # testes do motor e do ViewModel
```

Requer JDK 17 ou mais novo para rodar o Gradle; o JDK 21 do projeto é baixado automaticamente.

## Modo prova

- Ligado pelo botão "Modo prova" (qualquer pessoa pode ligar). Fica ligado mesmo
  fechando o app (estado em `~/.compose-playground/modo-prova`).
- Enquanto ligado, o editor só aceita colar o que foi copiado **dentro** do
  playground. Conteúdo de fora (navegador, outros apps) é bloqueado e o aluno
  vê um aviso.
- Desligar pede a senha do professor, definida ao gerar o app:

  ```bash
  ./gradlew :app:run -PteacherPassword=minha-senha
  ./gradlew :app:packageDistributionForCurrentOS -PteacherPassword=minha-senha
  ```

  Só o hash da senha vai para dentro do app. Sem `-PteacherPassword`, desligar
  não pede senha (útil em desenvolvimento).
- "Exportar" salva o arquivo aberto, o projeto atual (.zip) ou tudo (.zip).
