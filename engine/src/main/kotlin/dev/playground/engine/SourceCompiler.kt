package dev.playground.engine

import dev.playground.engine.dependencies.Library

/** Porta de compilação: o resto do app depende só desta abstração. */
fun interface SourceCompiler {
    /**
     * Compila [sources] juntos, como um único módulo, com as bibliotecas opcionais de [libraries]
     * no classpath. Não lança exceção por erro no código do aluno: erros voltam como [CompilationResult.Failure].
     */
    suspend fun compile(sources: List<SourceFile>, libraries: Set<Library>): CompilationResult

    /** Compila só com as bibliotecas incluídas por padrão. */
    suspend fun compile(sources: List<SourceFile>): CompilationResult = compile(sources, emptySet())
}
