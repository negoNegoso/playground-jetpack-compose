package dev.playground.app.preview

import dev.playground.engine.SourceFile

/**
 * Convenção do playground: o aluno escreve `@Composable fun App()`.
 * Geramos um arquivo extra que expõe essa função como um lambda, para o
 * app hospedeiro poder renderizá-la sem reflexão sobre a assinatura interna
 * que o compilador do Compose gera.
 */
object PreviewEntryPoint {
    const val ENTRY_FUNCTION = "App"
    const val ENTRY_CLASS = "PlaygroundGeneratedEntry"
    private const val FILE_NAME = "$ENTRY_CLASS.kt"

    fun source(): SourceFile = SourceFile(
        name = FILE_NAME,
        content = """
            import androidx.compose.runtime.Composable

            object $ENTRY_CLASS {
                val content: @Composable () -> Unit = { $ENTRY_FUNCTION() }
            }
        """.trimIndent(),
    )

    /** Remove diagnósticos do arquivo gerado, que não interessam ao aluno. */
    fun isGenerated(fileName: String?): Boolean = fileName == FILE_NAME
}
