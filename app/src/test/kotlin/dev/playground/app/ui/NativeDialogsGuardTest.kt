package dev.playground.app.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * O app do aluno roda com `compose.layers.type=WINDOW` (o preview é um painel Swing). Nesse modo, um
 * diálogo desenhado na cena (`AlertDialog`, `Dialog` de `androidx.compose.ui.window`) vira uma
 * camada cujo desenho do fundo escurecido não tem limite: a janela da camada cresce para cerca de
 * 1 bilhão de pixels e o app fecha com "Can't represent a width of … in Constraints" (v2.0.0 no Mac,
 * escolha de semestre). Diálogos do aluno precisam ser janelas reais (`PlaygroundDialog`).
 */
class NativeDialogsGuardTest {
    private val forbidden = listOf(
        Regex("""\bAlertDialog\s*\("""),
        Regex("""\bBasicAlertDialog\s*\("""),
        Regex("""import\s+androidx\.compose\.ui\.window\.Dialog\s*$""", RegexOption.MULTILINE),
    )

    @Test
    fun appDoAlunoSoUsaDialogosEmJanelaReal() {
        val sources = File("src/main/kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(sources.isNotEmpty(), "fontes do app não encontradas")
        val offenders = sources.filter { file -> val text = file.readText(); forbidden.any { it.containsMatchIn(text) } }
        assertTrue(offenders.isEmpty(), "Use PlaygroundDialog (janela real) em vez de diálogo na cena: ${offenders.map { it.name }}")
    }
}
