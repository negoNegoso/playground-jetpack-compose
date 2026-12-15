package dev.playground.app.presentation

import dev.playground.designsystem.components.LibraryRowStatus
import dev.playground.designsystem.components.LibraryRowUiState
import dev.playground.engine.dependencies.DependencyResolver
import dev.playground.engine.dependencies.LibraryCatalog

/** Linhas da tela Bibliotecas para um projeto, a partir do `build.gradle.kts` dele. */
object ProjectLibraries {
    private val resolver = DependencyResolver()

    /** Catálogo embutido com o estado de cada biblioteca em [buildScript] (null = projeto sem o arquivo). */
    fun rows(buildScript: String?): List<LibraryRowUiState> {
        val chosen = resolver.resolve(buildScript).libraries
        return LibraryCatalog.all.map { library ->
            LibraryRowUiState(
                id = library.id,
                name = library.name,
                coordinates = "${library.coordinates}:${library.version}",
                description = library.description,
                status = when {
                    library.includedByDefault -> LibraryRowStatus.Included
                    library in chosen -> LibraryRowStatus.Added
                    else -> LibraryRowStatus.Available
                },
            )
        }
    }
}
