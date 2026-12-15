package dev.playground.engine.dependencies

/**
 * Catálogo das bibliotecas embutidas no instalador. Biblioteca nova entra aqui e no
 * `app/build.gradle.kts` e sai numa release: a atualização automática leva às máquinas da sala.
 */
object LibraryCatalog {
    /** Ícones do Material: opcional porque o jar tem ~38 MB e deixaria toda compilação mais lenta. */
    val materialIconsExtended = Library(
        id = "material-icons-extended",
        coordinates = "org.jetbrains.compose.material:material-icons-extended",
        version = "1.7.3",
        name = "Material Icons Extended",
        description = "Todos os ícones do Material (Icons.Filled.Home, Icons.Outlined.Star...).",
        includedByDefault = false,
        aliases = listOf("androidx.compose.material:material-icons-extended", "androidx.compose.material:material-icons-core"),
        jarPrefixes = listOf("material-icons-extended", "material-icons-core"),
        packages = listOf("androidx.compose.material.icons"),
    )

    /** Todas as bibliotecas, opcionais primeiro. */
    val all: List<Library> = listOf(
        materialIconsExtended,
        Library(
            id = "compose",
            coordinates = "org.jetbrains.compose.material3:material3",
            version = "1.13.0",
            name = "Compose e Material 3",
            description = "Layouts, botões, textos, estado e animação.",
            includedByDefault = true,
            aliases = listOf(
                "androidx.compose.material3:material3",
                "androidx.compose.ui:ui",
                "androidx.compose.foundation:foundation",
                "androidx.compose.runtime:runtime",
                "androidx.compose.animation:animation",
                "org.jetbrains.compose.ui:ui",
                "org.jetbrains.compose.foundation:foundation",
                "org.jetbrains.compose.runtime:runtime",
                "org.jetbrains.compose.animation:animation",
            ),
        ),
        Library(
            id = "navigation-compose",
            coordinates = "org.jetbrains.androidx.navigation:navigation-compose",
            version = "2.10.0",
            name = "Navigation Compose",
            description = "NavHost e rotas, inclusive rotas tipadas com @Serializable.",
            includedByDefault = true,
            aliases = listOf("androidx.navigation:navigation-compose"),
        ),
        Library(
            id = "lifecycle-viewmodel-compose",
            coordinates = "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose",
            version = "2.11.0",
            name = "Lifecycle ViewModel Compose",
            description = "ViewModel e viewModel() nas telas.",
            includedByDefault = true,
            aliases = listOf("androidx.lifecycle:lifecycle-viewmodel-compose"),
        ),
        Library(
            id = "kotlinx-coroutines",
            coordinates = "org.jetbrains.kotlinx:kotlinx-coroutines-core",
            version = "1.11.0",
            name = "Kotlin Coroutines",
            description = "launch, delay e Flow.",
            includedByDefault = true,
            aliases = listOf("org.jetbrains.kotlinx:kotlinx-coroutines-android"),
        ),
        Library(
            id = "kotlinx-serialization-json",
            coordinates = "org.jetbrains.kotlinx:kotlinx-serialization-json",
            version = "1.13.0",
            name = "Kotlin Serialization JSON",
            description = "@Serializable e Json.encodeToString.",
            includedByDefault = true,
            aliases = listOf("org.jetbrains.kotlinx:kotlinx-serialization-core"),
        ),
        Library(
            id = "kotlinx-datetime",
            coordinates = "org.jetbrains.kotlinx:kotlinx-datetime",
            version = "0.7.1",
            name = "Kotlin Datetime",
            description = "Datas e horas.",
            includedByDefault = true,
        ),
    )

    /** A biblioteca de [coordinates] ("grupo:artefato"), pela coordenada principal ou por um alias. */
    fun find(coordinates: String): Library? = all.firstOrNull { it.matches(coordinates) }
}
