package dev.playground.app.preview

import androidx.compose.runtime.Composable
import java.net.URLClassLoader
import java.nio.file.Path

/** Carrega o composable compilado. Cada compilação ganha um ClassLoader novo e isolado. */
fun interface PreviewLoader {
    fun load(classesDir: Path): Result<@Composable () -> Unit>
}

class ClassLoaderPreviewLoader(
    /** Pai compartilhado: garante que o código do aluno use o MESMO runtime Compose do app. */
    private val parent: ClassLoader = ClassLoaderPreviewLoader::class.java.classLoader,
) : PreviewLoader {

    override fun load(classesDir: Path): Result<@Composable () -> Unit> = runCatching {
        val loader = URLClassLoader(arrayOf(classesDir.toUri().toURL()), parent)
        val entryClass = loader.loadClass(PreviewEntryPoint.ENTRY_CLASS)
        val instance = entryClass.getField("INSTANCE").get(null)
        @Suppress("UNCHECKED_CAST")
        entryClass.getMethod("getContent").invoke(instance) as @Composable () -> Unit
    }
}
