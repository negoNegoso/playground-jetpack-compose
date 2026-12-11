# Compose Playground

Playground desktop (Windows, Linux e macOS) para escrever e rodar código
Jetpack Compose **offline**, com preview interativo ao lado do editor.
Feito para aulas e provas.

## Como funciona

1. O aluno escreve `@Composable fun App()` no editor.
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
| `app`    | App Compose Desktop: `preview` (carregamento e ponto de entrada), `presentation` (`PlaygroundViewModel`, estado), `ui` (tela e componentes). |

## Rodando

```bash
./gradlew :app:run     # abre o playground
./gradlew test         # testes do motor e do ViewModel
```

Requer JDK 21.
