package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import org.jetbrains.skia.Bitmap
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ExamQuestionComponentsTest {
    private val events = mutableListOf<String>()

    private val tabs = listOf(
        QuestionTabUiState("Questão 1", "Dissertativa", answered = true),
        QuestionTabUiState("Questão 2", "Dissertativa", answered = false),
        QuestionTabUiState("Questão 3", "Prática", answered = false),
    )

    private fun ComposeUiTest.inWidth(width: Dp, content: @androidx.compose.runtime.Composable () -> Unit) = setContent {
        AcademicTheme { Box(Modifier.width(width)) { content() } }
    }

    private val zoomedIn = SemanticsMatcher("zoom em %") {
        it.config.getOrElseNullable(SemanticsProperties.StateDescription) { null }?.endsWith("%") == true
    }

    private fun stateIs(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun png(width: Int = 40, height: Int = 30): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    /** Cabeçalho PNG válido (assinatura + IHDR) seguido de lixo. */
    private fun corruptPng(): ByteArray {
        val valid = png()
        val headerSize = 8 + 25
        return valid.copyOf(headerSize) + ByteArray(200) { (it * 37).toByte() }
    }

    /** PNG com conteúdo variado (IDAT grande), para cortar ou estragar no meio. */
    private fun noisyPng(): ByteArray {
        val image = BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 200) for (y in 0 until 200) image.setRGB(x, y, (x * 7919 + y * 104729) xor (x * y))
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    private val bitmap: ImageBitmap by lazy { Bitmap().apply { allocN32Pixels(200, 100) }.asComposeImageBitmap() }

    // ExamQuestionTabs

    @Test
    fun `em 1280 mostra as abas e o tipo`() = runComposeUiTest {
        inWidth(1280.dp) { ExamQuestionTabs(tabs, selected = 0, onSelect = { events += "aba:$it" }) }
        onNodeWithText("Questão 1").assertIsDisplayed()
        onNodeWithText("Questão 3").assertIsDisplayed()
        onAllNodesWithText("Questão 1 de 3 · Dissertativa").assertCountEquals(0)
        onNodeWithText("Questão 3").performClick()
        assertEquals(listOf("aba:2"), events)
    }

    @Test
    fun `em 1280 aba respondida tem descricao respondida`() = runComposeUiTest {
        inWidth(1280.dp) { ExamQuestionTabs(tabs, selected = 0, onSelect = {}) }
        onNodeWithContentDescription("Questão 1 · Dissertativa", substring = true).assert(stateIs("respondida"))
        onNodeWithContentDescription("Questão 2 · Dissertativa", substring = true).assert(stateIs("sem resposta"))
    }

    @Test
    fun `em 360 as abas viram seletor`() = runComposeUiTest {
        inWidth(360.dp) { ExamQuestionTabs(tabs, selected = 1, onSelect = { events += "aba:$it" }) }
        onNodeWithText("Questão 2 de 3 · Dissertativa", substring = true).assertIsDisplayed()
        onAllNodesWithText("Questão 3").assertCountEquals(0)
        onNodeWithText("Questão 2 de 3 · Dissertativa", substring = true).performClick()
        onNodeWithText("Questão 3").performClick()
        assertEquals(listOf("aba:2"), events)
    }

    @Test
    fun `em 360 o seletor diz se a questao escolhida foi respondida`() = runComposeUiTest {
        inWidth(360.dp) { ExamQuestionTabs(tabs, selected = 0, onSelect = {}) }
        onNodeWithContentDescription("Escolher questão").assert(stateIs("respondida"))
        onNodeWithContentDescription("Escolher questão").performClick()
        onNodeWithText("Dissertativa · respondida").assertIsDisplayed()
    }

    // QuestionStatement

    @Test
    fun `em 360 imagem que falhou mostra o aviso`() = runComposeUiTest {
        inWidth(360.dp) { QuestionStatement("Explique o código.", StatementImageUiState.Failed, onOpenImage = {}) }
        onNodeWithText("Explique o código.").assertIsDisplayed()
        onNodeWithText("A imagem não chegou. Avise o professor.").assertIsDisplayed()
    }

    @Test
    fun `em 1280 imagem que falhou mostra o aviso`() = runComposeUiTest {
        inWidth(1280.dp) { QuestionStatement("Explique.", StatementImageUiState.Failed, onOpenImage = {}) }
        onNodeWithText("A imagem não chegou. Avise o professor.").assertIsDisplayed()
    }

    @Test
    fun `sem imagem so mostra o enunciado`() = runComposeUiTest {
        inWidth(360.dp) { QuestionStatement("Explique.", StatementImageUiState.None, onOpenImage = {}) }
        onNodeWithText("Explique.").assertIsDisplayed()
        onAllNodesWithText("Clique para ampliar").assertCountEquals(0)
        onAllNodesWithText("A imagem não chegou. Avise o professor.").assertCountEquals(0)
    }

    @Test
    fun `imagem carregando mostra a espera`() = runComposeUiTest {
        inWidth(360.dp) { QuestionStatement("Explique.", StatementImageUiState.Loading, onOpenImage = {}) }
        onNodeWithText("Carregando a imagem…").assertIsDisplayed()
    }

    @Test
    fun `em 1280 clique na imagem chama onOpenImage`() = runComposeUiTest {
        inWidth(1280.dp) { QuestionStatement("Explique.", StatementImageUiState.Ready(png()), onOpenImage = { events += "abrir" }) }
        onNodeWithText("Clique para ampliar").assertIsDisplayed()
        onNodeWithContentDescription("Imagem da questão. Clique para ampliar").performClick()
        assertEquals(listOf("abrir"), events)
    }

    @Test
    fun `em 360 clique na imagem chama onOpenImage`() = runComposeUiTest {
        inWidth(360.dp) { QuestionStatement("Explique.", StatementImageUiState.Ready(png()), onOpenImage = { events += "abrir" }) }
        onNodeWithContentDescription("Imagem da questão. Clique para ampliar").performClick()
        assertEquals(listOf("abrir"), events)
    }

    @Test
    fun `bytes que nao decodificam mostram o mesmo aviso de falha`() = runComposeUiTest {
        inWidth(1280.dp) { QuestionStatement("Explique.", StatementImageUiState.Ready(corruptPng()), onOpenImage = { events += "abrir" }) }
        onNodeWithText("A imagem não chegou. Avise o professor.").assertIsDisplayed()
        onAllNodesWithText("Clique para ampliar").assertCountEquals(0)
        onAllNodesWithContentDescription("Imagem da questão. Clique para ampliar").assertCountEquals(0)
    }

    @Test
    fun `decodificar nunca lanca`() {
        assertNotNull(decodeStatementImage(png()))
        assertNull(decodeStatementImage(corruptPng()))
        // O Skia sozinho aceitaria estes dois e desenharia lixo no lugar do aviso.
        val noisy = noisyPng()
        assertNull(decodeStatementImage(noisy.copyOf(noisy.size / 2)))
        assertNull(decodeStatementImage(noisy.copyOf().also { for (i in 100 until 300) it[i] = (it[i] + 1).toByte() }))
        assertNull(decodeStatementImage(ByteArray(0)))
        assertNull(decodeStatementImage("não é imagem".toByteArray()))
    }

    @Test
    fun `ready compara pelo conteudo dos bytes`() {
        assertEquals(StatementImageUiState.Ready(byteArrayOf(1, 2)), StatementImageUiState.Ready(byteArrayOf(1, 2)))
        assertEquals(StatementImageUiState.Ready(byteArrayOf(1, 2)).hashCode(), StatementImageUiState.Ready(byteArrayOf(1, 2)).hashCode())
    }

    // EssayAnswerField

    @Test
    fun `em 1280 mostra rotulo salvo e contador e aceita digitacao`() = runComposeUiTest {
        inWidth(1280.dp) {
            EssayAnswerField(
                value = "Olá",
                onValueChange = { events += "texto:$it" },
                savedText = "Salvo há 1 s em questao-1.md",
                counterText = "412 de 20 000 caracteres",
                enabled = true,
            )
        }
        onNodeWithText("Sua resposta").assertIsDisplayed()
        onNodeWithText("Salvo há 1 s em questao-1.md").assertIsDisplayed()
        onNodeWithText("412 de 20 000 caracteres").assertIsDisplayed()
        onNodeWithText("Olá").performTextInput("!")
        assertTrue(events.any { it.startsWith("texto:") && it.contains("!") })
    }

    @Test
    fun `em 360 sem salvamento ainda mostra so o contador`() = runComposeUiTest {
        inWidth(360.dp) {
            EssayAnswerField("", {}, savedText = null, counterText = "0 de 20 000 caracteres", enabled = true)
        }
        onNodeWithText("Sua resposta").assertIsDisplayed()
        onNodeWithText("0 de 20 000 caracteres").assertIsDisplayed()
    }

    @Test
    fun `desabilitada nao aceita digitacao`() = runComposeUiTest {
        inWidth(360.dp) {
            EssayAnswerField(
                "Olá", { events += "texto:$it" }, savedText = null, counterText = "3 de 20 000 caracteres", enabled = false,
            )
        }
        onNodeWithText("Olá").assertIsNotEnabled()
        assertFails { onNodeWithText("Olá").performTextInput("!") }
        assertEquals(emptyList(), events)
    }

    @Test
    fun `fillHeight estica o campo e deixa o contador no pe da altura dada`() = runComposeUiTest {
        setContent {
            AcademicTheme {
                Column(Modifier.width(500.dp).height(160.dp)) {
                    EssayAnswerField(
                        "Olá", {}, savedText = "Salvo há 1 s em questao-1.md", counterText = "3 de 20 000 caracteres",
                        enabled = true, modifier = Modifier.weight(1f), fillHeight = true,
                    )
                }
            }
        }
        val counter = onNodeWithText("3 de 20 000 caracteres").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(counter.bottom <= 160.dp, "contador termina em ${counter.bottom}")
        onNodeWithText("Salvo há 1 s em questao-1.md").assertIsDisplayed()
        val field = onNodeWithText("Olá").getUnclippedBoundsInRoot()
        assertTrue(field.bottom > 100.dp, "o campo ocupa a altura que sobra (vai até ${field.bottom})")
    }

    // ImageViewerDialog (conteúdo; a janela em si não abre em teste sem tela)

    @Test
    fun `visualizador comeca em caber e da zoom`() = runComposeUiTest {
        setContent {
            AcademicTheme { Box(Modifier.width(800.dp).height(600.dp)) { ImageViewerContent(bitmap, onClose = { events += "fechar" }) } }
        }
        val image = onNodeWithContentDescription("Imagem ampliada")
        image.assert(stateIs("Ajustada à janela"))
        onNodeWithText("+").performClick()
        image.assert(zoomedIn)
        onNodeWithText("Caber").performClick()
        image.assert(stateIs("Ajustada à janela"))
        onNodeWithText("−").performClick()
        image.assert(zoomedIn)
        onNodeWithText("Fechar").performClick()
        assertEquals(listOf("fechar"), events)
    }

    @Test
    fun `visualizador em 360 mostra os botoes`() = runComposeUiTest {
        setContent {
            AcademicTheme { Box(Modifier.width(360.dp).height(480.dp)) { ImageViewerContent(bitmap, onClose = {}) } }
        }
        onNodeWithText("−").assertIsDisplayed()
        onNodeWithText("Caber").assertIsDisplayed()
        onNodeWithText("+").assertIsDisplayed()
        onNodeWithText("Fechar").assertIsDisplayed()
    }
}
