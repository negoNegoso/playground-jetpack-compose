package dev.playground.engine.dependencies

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class BuildScriptParserTest {

    @Test
    fun `le declaracao com versao e linha`() {
        val parsed = BuildScriptParser.parse(
            """
            dependencies {
                implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
            }
            """.trimIndent(),
        )

        assertEquals(
            listOf(DependencyDeclaration("org.jetbrains.compose.material:material-icons-extended", "1.7.3", 2)),
            parsed.declarations,
        )
        assertTrue(parsed.ignoredLines.isEmpty())
    }

    @Test
    fun `le declaracao sem versao e com espacos`() {
        val parsed = BuildScriptParser.parse("dependencies {\n  implementation ( \" a.b:c \" )\n}")

        assertEquals(listOf(DependencyDeclaration("a.b:c", null, 2)), parsed.declarations)
    }

    @Test
    fun `le bloco escrito numa linha so`() {
        val parsed = BuildScriptParser.parse("""dependencies { implementation("a:b:1") }""")

        assertEquals(listOf(DependencyDeclaration("a:b", "1", 1)), parsed.declarations)
    }

    @Test
    fun `ignora comentarios e o que esta fora do bloco`() {
        val parsed = BuildScriptParser.parse(
            """
            plugins { kotlin("jvm") }
            // implementation("fora:comentario:1")
            dependencies {
                /* implementation("bloco:comentado:1")
                   ainda comentado */
                implementation("a:b:1") // comentário no fim
            }
            implementation("fora:do-bloco:1")
            """.trimIndent(),
        )

        assertEquals(listOf(DependencyDeclaration("a:b", "1", 6)), parsed.declarations)
        assertTrue(parsed.ignoredLines.isEmpty())
    }

    @Test
    fun `linha desconhecida dentro do bloco vai para ignoradas`() {
        val parsed = BuildScriptParser.parse(
            """
            dependencies {
                testImplementation("a:b:1")
                implementation('a:c:1')
                implementation(libs.navigation)
            }
            """.trimIndent(),
        )

        assertTrue(parsed.declarations.isEmpty())
        assertEquals(listOf(2, 3, 4), parsed.ignoredLines)
    }

    @Test
    fun `texto vazio ou bloco vazio nao gera nada`() {
        listOf("", "   \n", "dependencies {}", "dependencies {\n}\n// fim").forEach { text ->
            val parsed = BuildScriptParser.parse(text)
            assertTrue(parsed.declarations.isEmpty() && parsed.ignoredLines.isEmpty(), text)
        }
    }

    @Test
    fun `coordenada sem artefato vai para ignoradas`() {
        val parsed = BuildScriptParser.parse("dependencies {\n implementation(\"sem-dois-pontos\")\n}")

        assertTrue(parsed.declarations.isEmpty())
        assertEquals(listOf(2), parsed.ignoredLines)
    }

    @Test
    fun `arquivo enorme com muitas chaves e lido rapido`() {
        lateinit var parsed: ParsedBuildScript
        val time = measureTime { parsed = BuildScriptParser.parse("{}".repeat(250_000) + "\ndependencies { implementation(\"a:b:1\") }") }

        assertTrue(time < 2.seconds, "levou $time")
        assertEquals(listOf(DependencyDeclaration("a:b", "1", 2)), parsed.declarations)
    }

    @Test
    fun `chaves, barras e aspas escapadas dentro de textos nao atrapalham`() {
        val parsed = BuildScriptParser.parse(
            """
            android {
                defaultConfig {
                    buildConfigField("String", "API", "\"https://api.x.com\"")
                    resValue("string", "x", "{")
                    val modelo = ${"\"\"\""}texto com } e // dentro${"\"\"\""}
                }
            }
            dependencies {
                implementation("a:b:1")
            }
            """.trimIndent(),
        )

        assertEquals(listOf(DependencyDeclaration("a:b", "1", 9)), parsed.declarations)
        assertTrue(parsed.ignoredLines.isEmpty())
    }
}
