package dev.playground.engine

/** Porta de compilação: o resto do app depende só desta abstração. */
fun interface SourceCompiler {
    suspend fun compile(sources: List<SourceFile>): CompilationResult
}
