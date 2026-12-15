package dev.playground.engine

/** Porta de compilação: o resto do app depende só desta abstração. */
fun interface SourceCompiler {
    /**
     * Compila [sources] juntos, como um único módulo. Não lança exceção por erro no
     * código do aluno: erros voltam como [CompilationResult.Failure].
     */
    suspend fun compile(sources: List<SourceFile>): CompilationResult
}
