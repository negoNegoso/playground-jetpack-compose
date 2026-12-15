package dev.playground.engine.dependencies

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BuildScriptEditorTest {

    private val icons = LibraryCatalog.materialIconsExtended
    private val line = icons.declaration

    private fun declared(text: String) = DependencyResolver().resolve(text).libraries.contains(icons)

    @Test
    fun `sem arquivo cria um build gradle kts minimo`() {
        val text = BuildScriptEditor.add(null, icons)

        assertTrue(declared(text))
        assertTrue(text.startsWith("//"), text)
        assertTrue("dependencies {\n    $line\n}" in text, text)
    }

    @Test
    fun `adiciona dentro do bloco existente mantendo o resto`() {
        val original = "plugins { kotlin(\"jvm\") }\n\ndependencies {\n    implementation(\"a:b:1\")\n}\n// fim\n"

        val text = BuildScriptEditor.add(original, icons)

        assertEquals("plugins { kotlin(\"jvm\") }\n\ndependencies {\n    implementation(\"a:b:1\")\n    $line\n}\n// fim\n", text)
    }

    @Test
    fun `sem bloco acrescenta um no fim`() {
        val text = BuildScriptEditor.add("// só comentário", icons)

        assertEquals("// só comentário\n\ndependencies {\n    $line\n}\n", text)
    }

    @Test
    fun `ja declarada nao muda nada`() {
        val original = "dependencies {\n    implementation(\"androidx.compose.material:material-icons-extended\")\n}\n"

        assertEquals(original, BuildScriptEditor.add(original, icons))
    }

    @Test
    fun `remove todas as linhas da biblioteca, aliases incluidos`() {
        val original = """
            dependencies {
                $line
                implementation("a:b:1")
                implementation("androidx.compose.material:material-icons-extended:1.7.3")
            }
        """.trimIndent()

        val text = BuildScriptEditor.remove(original, icons)

        assertEquals("dependencies {\n    implementation(\"a:b:1\")\n}", text)
    }

    @Test
    fun `remove de bloco escrito numa linha so`() {
        val text = BuildScriptEditor.remove("dependencies { $line }", icons)

        assertEquals("dependencies { }", text)
        assertTrue(!declared(text))
    }

    @Test
    fun `remover o que nao esta declarado nao muda nada`() {
        val original = "dependencies {\n    implementation(\"a:b:1\")\n}"

        assertEquals(original, BuildScriptEditor.remove(original, icons))
    }
}
