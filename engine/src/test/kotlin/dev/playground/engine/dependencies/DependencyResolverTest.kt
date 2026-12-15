package dev.playground.engine.dependencies

import dev.playground.engine.Severity
import dev.playground.engine.SourceFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DependencyResolverTest {

    private val resolver = DependencyResolver()
    private val icons = LibraryCatalog.find("org.jetbrains.compose.material:material-icons-extended")!!

    private fun script(vararg lines: String) = "dependencies {\n" + lines.joinToString("\n") + "\n}"

    @Test
    fun `sem build gradle kts usa so as incluidas por padrao`() {
        val resolution = resolver.resolve(null)

        assertEquals(LibraryCatalog.all.filter { it.includedByDefault }.toSet(), resolution.libraries)
        assertTrue(resolution.diagnostics.isEmpty())
        assertTrue(icons !in resolution.libraries)
    }

    @Test
    fun `biblioteca opcional declarada entra no conjunto`() {
        val resolution = resolver.resolve(script("""implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")"""))

        assertTrue(icons in resolution.libraries)
        assertTrue(resolution.diagnostics.isEmpty())
    }

    @Test
    fun `coordenada do android e aceita`() {
        val resolution = resolver.resolve(script("""implementation("androidx.compose.material:material-icons-extended:1.7.3")"""))

        assertTrue(icons in resolution.libraries)
        assertTrue(resolution.diagnostics.isEmpty())
    }

    @Test
    fun `biblioteca fora do catalogo vira erro na linha`() {
        val resolution = resolver.resolve(script("""implementation("io.coil-kt:coil-compose:2.7.0")"""))

        val error = resolution.diagnostics.single()
        assertEquals(Severity.ERROR, error.severity)
        assertEquals(BuildScriptParser.FILE_NAME, error.file)
        assertEquals(2, error.line)
        assertTrue("io.coil-kt:coil-compose" in error.message && "não está disponível offline" in error.message, error.message)
        assertTrue("material-icons-extended" in error.message, error.message)
    }

    @Test
    fun `versao diferente da embutida vira aviso`() {
        val resolution = resolver.resolve(script("""implementation("org.jetbrains.compose.material:material-icons-extended:1.6.0")"""))

        val warning = resolution.diagnostics.single()
        assertEquals(Severity.WARNING, warning.severity)
        assertTrue("1.6.0" in warning.message && "1.7.3" in warning.message, warning.message)
        assertTrue(icons in resolution.libraries)
    }

    @Test
    fun `linha ignorada vira aviso`() {
        val resolution = resolver.resolve(script("""testImplementation("a:b:1")"""))

        val warning = resolution.diagnostics.single()
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(2, warning.line)
        assertTrue("Linha ignorada" in warning.message, warning.message)
    }

    @Test
    fun `incluida por padrao declarada nao gera diagnostico`() {
        val resolution = resolver.resolve(script("""implementation("androidx.navigation:navigation-compose")"""))

        assertTrue(resolution.diagnostics.isEmpty(), resolution.diagnostics.toString())
    }

    @Test
    fun `import de opcional nao declarada gera dica na linha do import`() {
        val source = SourceFile(
            "telas/Inicio.kt",
            "package telas\n\nimport androidx.compose.material.icons.Icons\nimport androidx.compose.material3.Text\n",
        )

        val hints = resolver.importHints(listOf(source), resolver.resolve(null).libraries)

        val hint = hints.single()
        assertEquals(Severity.WARNING, hint.severity)
        assertEquals("telas/Inicio.kt", hint.file)
        assertEquals(3, hint.line)
        assertTrue(
            """implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")""" in hint.message,
            hint.message,
        )
    }

    @Test
    fun `import de opcional declarada nao gera dica`() {
        val source = SourceFile("Main.kt", "import androidx.compose.material.icons.filled.Home")

        assertTrue(resolver.importHints(listOf(source), setOf(icons)).isEmpty())
    }

    @Test
    fun `bloco padrao do Android Studio compila com avisos e sem erro`() {
        val resolution = resolver.resolve(
            script(
                """implementation("androidx.core:core-ktx:1.15.0")""",
                """implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")""",
                """implementation("androidx.activity:activity-compose:1.9.3")""",
                """implementation(platform("androidx.compose:compose-bom:2024.12.01"))""",
                """implementation("androidx.compose.ui:ui")""",
                """implementation("androidx.compose.ui:ui-graphics")""",
                """implementation("androidx.compose.ui:ui-tooling-preview")""",
                """implementation("androidx.compose.material3:material3")""",
            ),
        )

        assertTrue(!resolution.hasErrors, resolution.diagnostics.toString())
        assertTrue(resolution.diagnostics.any { "só existe no Android" in it.message })
        assertTrue(resolution.diagnostics.any { "Linha ignorada" in it.message && it.line == 5 })
    }

    @Test
    fun `artefatos que ja vem no app nao sao erro`() {
        val resolution = resolver.resolve(
            script(
                """implementation("androidx.compose.material:material")""",
                """implementation("org.jetbrains.compose.ui:ui-tooling-preview:1.13.0")""",
                """implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")""",
            ),
        )

        assertTrue(resolution.diagnostics.isEmpty(), resolution.diagnostics.toString())
        assertTrue(icons in resolution.libraries)
    }

    @Test
    fun `coordenada do android com versao propria nao gera aviso de versao`() {
        val resolution = resolver.resolve(
            script(
                """implementation("androidx.navigation:navigation-compose:2.8.4")""",
                """implementation("org.jetbrains.compose.material3:material3:1.9.0")""",
            ),
        )

        assertTrue(resolution.diagnostics.isEmpty(), resolution.diagnostics.toString())
    }
}
