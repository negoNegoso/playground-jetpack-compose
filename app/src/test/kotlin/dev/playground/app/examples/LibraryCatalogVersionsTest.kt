package dev.playground.app.examples

import dev.playground.engine.dependencies.LibraryCatalog
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** O catálogo mostra ao aluno a versão que de fato vem no app: falha se o build mudar e o catálogo não. */
class LibraryCatalogVersionsTest {

    private val jars = System.getProperty("java.class.path").split(File.pathSeparator).map { File(it).name }

    @Test
    fun `cada biblioteca do catalogo esta no classpath do app na versao anunciada`() {
        LibraryCatalog.all.forEach { library ->
            val artifact = library.coordinates.substringAfter(':')
            assertTrue(
                jars.any { it.startsWith("$artifact-") && "-${library.version}" in it },
                "${library.coordinates}:${library.version} não está no classpath do app",
            )
        }
    }
}
