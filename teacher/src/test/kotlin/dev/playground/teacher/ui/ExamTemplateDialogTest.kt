package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.assignment.ExamFilePicker
import dev.playground.teacher.presentation.ExamEditorState
import dev.playground.teacher.ui.components.ExamTemplateEditor
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ExamTemplateDialogTest {
    private val dir: Path = Files.createTempDirectory("editor-prova")

    /** Picker falso: devolve os caminhos preparados pelo teste e conta as chamadas. */
    private class FakePicker(var image: Path? = null, var project: Path? = null) : ExamFilePicker {
        var imageCalls = 0
        override fun pickImage(): Path? = image.also { imageCalls++ }
        override fun pickProjectFolder(): Path? = project
    }

    private fun pngFile(): Path = dir.resolve("diagrama.png").also {
        val bytes = ByteArrayOutputStream().also { out ->
            ImageIO.write(BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", out)
        }.toByteArray()
        Files.write(it, bytes)
    }

    /** Espera uma leitura de disco (feita fora da thread da tela) terminar e aparecer o texto [text]. */
    private fun ComposeUiTest.awaitText(text: String, substring: Boolean = false) =
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    private fun projectFolder(): Path = Files.createDirectory(dir.resolve("login-inicial")).also {
        Files.writeString(it.resolve("Main.kt"), "fun main() {}")
    }

    private fun ComposeUiTest.editor(
        width: Int,
        picker: ExamFilePicker = FakePicker(),
        initial: ExamEditorState = ExamEditorState.empty(),
        onSave: (ExamEditorState) -> Unit = {},
        onCancel: () -> Unit = {},
        saving: Boolean = false,
    ) {
        setContent {
            AcademicTheme {
                Box(Modifier.size(width.dp, 800.dp)) { ExamTemplateEditor(initial, picker, onSave, onCancel, saving = saving) }
            }
        }
    }

    private fun ComposeUiTest.fillValidExam(picker: FakePicker) {
        onNodeWithText("Nome da prova").performScrollTo().performTextInput("Prova 3 · Estados")
        statement(0).performTextInput("Explique o estado.")
        statement(1).performTextInput("Programe a tela.")
        picker.project = projectFolder()
        onAllNodesWithText("Escolher pasta do projeto…")[1].performScrollTo().performClick()
        awaitText("login-inicial · 1 arquivo")
    }

    /** Campo do enunciado da questão [index]: os campos de texto, na ordem, são o nome da prova e os enunciados. */
    private fun ComposeUiTest.statement(index: Int) = onAllNodes(hasSetTextAction())[index + 1].performScrollTo()

    @Test
    fun provaNovaComProblemaDeixaSalvarDesligadoEMostraOsErros() = runComposeUiTest {
        editor(360)
        onNodeWithText("Dissertativas 1 de 2 · Práticas 1 de 2").performScrollTo().assertIsDisplayed()
        onNodeWithText("Toda prova precisa de 1 ou 2 de cada tipo.").performScrollTo().assertIsDisplayed()
        onNodeWithText(ExamEditorState.EMPTY_TITLE).performScrollTo().assertIsDisplayed()
        onNodeWithText("O enunciado da questão 1 não pode ficar vazio.").performScrollTo().assertIsDisplayed()
        onNodeWithText("Salvar prova").assertIsNotEnabled()
    }

    @Test
    fun salvarProvaValidaDevolveOEstado() = runComposeUiTest {
        val picker = FakePicker()
        var saved: ExamEditorState? = null
        editor(1280, picker, onSave = { saved = it })
        fillValidExam(picker)
        onNodeWithText("login-inicial · 1 arquivo").performScrollTo().assertIsDisplayed()
        onNodeWithText("Salvar prova").assertIsEnabled().performClick()
        val state = assertNotNull(saved)
        assertEquals("Prova 3 · Estados", state.title)
        assertEquals(listOf("Explique o estado.", "Programe a tela."), state.questions.map { it.statement })
        assertTrue(state.canSave)
    }

    @Test
    fun escolherImagemPassaPeloPicker() = runComposeUiTest {
        val picker = FakePicker(image = pngFile())
        editor(360, picker)
        onAllNodesWithText("Escolher imagem…")[0].performScrollTo().performClick()
        assertEquals(1, picker.imageCalls)
        awaitText("diagrama.png · 1 KB")
        onNodeWithText("diagrama.png · 1 KB").performScrollTo().assertIsDisplayed()
        onAllNodesWithText("Escolher imagem…").assertCountEquals(1)
    }

    @Test
    fun imagemQueNaoEPngNemJpegMostraOMotivo() = runComposeUiTest {
        val notImage = dir.resolve("foto.png").also { Files.writeString(it, "não é imagem") }
        editor(1280, FakePicker(image = notImage))
        onAllNodesWithText("Escolher imagem…")[0].performScrollTo().performClick()
        awaitText("Use uma imagem PNG ou JPEG.")
        onAllNodesWithText("Escolher imagem…").assertCountEquals(2)
        onNodeWithText("Use uma imagem PNG ou JPEG.").performScrollTo().assertIsDisplayed()
        onNodeWithText("Salvar prova").assertIsNotEnabled()
    }

    @Test
    fun cancelarOPickerNaoMudaNada() = runComposeUiTest {
        editor(1280, FakePicker(image = null))
        onAllNodesWithText("Escolher imagem…")[0].performScrollTo().performClick()
        onAllNodesWithText("Escolher imagem…").assertCountEquals(2)
    }

    @Test
    fun botoesDeAdicionarSomemNoLimite() = runComposeUiTest {
        editor(1280)
        onNodeWithText("+ Dissertativa").performScrollTo().performClick()
        onNodeWithText("Dissertativas 2 de 2 · Práticas 1 de 2").performScrollTo().assertIsDisplayed()
        onAllNodesWithText("+ Dissertativa").assertCountEquals(0)
        onNodeWithText("+ Prática").performScrollTo().performClick()
        onAllNodesWithText("+ Prática").assertCountEquals(0)
        onNodeWithText("Questão 4").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun janelaGrandeTemDuasColunasEPequenaUmaSo() = runComposeUiTest {
        editor(1280)
        val dados = onNodeWithText("Dados da prova").getBoundsInRoot()
        val questao = onNodeWithText("Questão 1").getBoundsInRoot()
        assertTrue(questao.left > dados.left, "questão à direita dos dados")
        assertTrue(questao.top < onNodeWithText("Composição").getBoundsInRoot().bottom, "questão ao lado, não embaixo")
    }

    @Test
    fun janelaPequenaEmpilhaTudoNumaColuna() = runComposeUiTest {
        editor(360)
        val composicao = onNodeWithText("Composição").getBoundsInRoot()
        val questao = onNodeWithText("Questão 1").getBoundsInRoot()
        assertTrue(questao.top > composicao.bottom, "questão embaixo da composição")
    }

    @Test
    fun cancelarFechaSemSalvar() = runComposeUiTest {
        var saved: ExamEditorState? = null
        var cancelled = false
        editor(360, onSave = { saved = it }, onCancel = { cancelled = true })
        onNodeWithText("Cancelar").performClick()
        assertTrue(cancelled)
        assertNull(saved)
    }

    @Test
    fun salvandoDesligaOBotaoEIgnoraCliques() = runComposeUiTest {
        val picker = FakePicker()
        var saves = 0
        editor(1280, picker, onSave = { saves++ }, saving = true)
        fillValidExam(picker)
        onNodeWithText("Salvar prova").assertIsNotEnabled().performClick()
        assertEquals(0, saves)
    }

    @Test
    fun imagemSumidaPermiteRemoverEFicarSemImagem() = runComposeUiTest {
        val sumida = ExamEditorState.empty().let { s ->
            s.edit(s.questions[0].key) { it.copy(imageError = ExamEditorState.MISSING_IMAGE) }
        }
        editor(1280, initial = sumida)
        onNodeWithText(ExamEditorState.MISSING_IMAGE, substring = true).performScrollTo().assertIsDisplayed()
        onNodeWithText("Remover").performScrollTo().performClick()
        onAllNodesWithText(ExamEditorState.MISSING_IMAGE, substring = true).assertCountEquals(0)
    }

    @Test
    fun erroDeProjetoEPorQuestaoELimpoAoEscolherOutroOuRemover() = runComposeUiTest {
        val picker = FakePicker(project = dir.resolve("nao-existe"))
        editor(1280, picker)
        onAllNodesWithText("Escolher pasta do projeto…")[1].performScrollTo().performClick()
        awaitText("Questão 2: Não foi possível ler o projeto", substring = true)
        // Escolher com sucesso na mesma questão limpa o erro.
        picker.project = projectFolder()
        onAllNodesWithText("Escolher pasta do projeto…")[1].performScrollTo().performClick()
        awaitText("login-inicial · 1 arquivo")
        onAllNodesWithText("Não foi possível ler o projeto", substring = true).assertCountEquals(0)
    }

    @Test
    fun erroDeProjetoSomeAoRemoverAQuestao() = runComposeUiTest {
        val picker = FakePicker(project = dir.resolve("nao-existe"))
        editor(1280, picker)
        onAllNodesWithText("Escolher pasta do projeto…")[0].performScrollTo().performClick()
        awaitText("Questão 1: Não foi possível ler o projeto", substring = true)
        onAllNodesWithText("Excluir")[0].performScrollTo().performClick()
        onAllNodesWithText("Não foi possível ler o projeto", substring = true).assertCountEquals(0)
    }

    @Test
    fun erroDeProjetoDeUmaQuestaoNaoApareceNaOutra() = runComposeUiTest {
        val picker = FakePicker(project = dir.resolve("nao-existe"))
        editor(1280, picker)
        onAllNodesWithText("Escolher pasta do projeto…")[0].performScrollTo().performClick()
        awaitText("Questão 1: Não foi possível ler o projeto", substring = true)
        picker.project = projectFolder()
        onAllNodesWithText("Escolher pasta do projeto…")[0].performScrollTo().performClick()
        awaitText("login-inicial · 1 arquivo")
        onAllNodesWithText("Não foi possível ler o projeto", substring = true).assertCountEquals(0)
        picker.project = dir.resolve("nao-existe")
        onNodeWithText("Escolher pasta do projeto…").performScrollTo().performClick()
        awaitText("Questão 2: Não foi possível ler o projeto", substring = true)
        onAllNodesWithText("Não foi possível ler o projeto", substring = true).assertCountEquals(1)
        onNodeWithText("Questão 2: Não foi possível ler o projeto", substring = true).assertExists()
    }

    @Test
    fun imagemEnormeMostraOTamanhoRealDoArquivo() = runComposeUiTest {
        val big = dir.resolve("enorme.png")
        java.io.RandomAccessFile(big.toFile(), "rw").use { it.setLength(17L * 1024 * 1024) }
        editor(1280, FakePicker(image = big))
        onAllNodesWithText("Escolher imagem…")[0].performScrollTo().performClick()
        awaitText("A imagem tem 17408 KB", substring = true)
        onNodeWithText("A imagem tem 17408 KB", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun erroDeLeituraDoProjetoSoBloqueiaSalvarSeAQuestaoFicouSemProjeto() = runComposeUiTest {
        val picker = FakePicker()
        editor(1280, picker)
        fillValidExam(picker)
        onNodeWithText("Salvar prova").assertIsEnabled()
        // Falha ao trocar: o projeto anterior fica, o erro aparece e salvar continua liberado.
        picker.project = dir.resolve("nao-existe")
        onNodeWithText("Trocar").performScrollTo().performClick()
        awaitText("Questão 2: Não foi possível ler o projeto", substring = true)
        onNodeWithText("login-inicial · 1 arquivo").assertExists()
        onNodeWithText("Salvar prova").assertIsEnabled()
    }

    @Test
    fun erroDeLeituraDoProjetoSemProjetoAnteriorDesligaSalvar() = runComposeUiTest {
        val picker = FakePicker()
        editor(1280, picker)
        fillValidExam(picker)
        picker.project = dir.resolve("nao-existe")
        onAllNodesWithText("Escolher pasta do projeto…")[0].performScrollTo().performClick()
        awaitText("Questão 1: Não foi possível ler o projeto", substring = true)
        onNodeWithText("Salvar prova").assertIsNotEnabled()
    }
}
