package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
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
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class QuestionEditorCardTest {
    private val events = mutableListOf<String>()

    private fun state(
        practical: Boolean = true,
        image: ImageBitmap? = null,
        error: String? = null,
        project: String? = null,
        up: Boolean = true,
        down: Boolean = true,
    ) = QuestionEditorUiState(
        number = 3,
        kindLabel = if (practical) "Prática" else "Dissertativa",
        isPractical = practical,
        statement = "Explique",
        image = image,
        imageCaption = if (image != null) "foto.png · 12 KB" else null,
        imageError = error,
        projectSummary = project,
        canMoveUp = up,
        canMoveDown = down,
    )

    private fun actions() = QuestionEditorActions(
        onStatementChange = { events += "texto:$it" },
        onPickImage = { events += "pickImage" },
        onRemoveImage = { events += "removeImage" },
        onPickProject = { events += "pickProject" },
        onRemoveProject = { events += "removeProject" },
        onMoveUp = { events += "up" },
        onMoveDown = { events += "down" },
        onRemove = { events += "remove" },
    )

    private fun ComposeUiTest.card(width: Dp, state: QuestionEditorUiState) = setContent {
        AcademicTheme { Box(Modifier.width(width)) { QuestionEditorCard(state, actions()) } }
    }

    private val bitmap: ImageBitmap by lazy {
        Bitmap().apply { allocN32Pixels(64, 64) }.asComposeImageBitmap()
    }

    @Test
    fun `larga mostra titulo tipo e botoes sem menu`() = runComposeUiTest {
        card(1280.dp, state())
        onNodeWithText("Questão 3").assertIsDisplayed()
        onNodeWithText("Prática").assertIsDisplayed()
        onNodeWithText("Excluir").performClick()
        onNodeWithContentDescription("Mover questão 3 para cima").performClick()
        onNodeWithContentDescription("Mover questão 3 para baixo").performClick()
        onAllNodesWithContentDescription("Mais ações da questão 3").assertCountEquals(0)
        assertEquals(listOf("remove", "up", "down"), events)
    }

    @Test
    fun `estreita esconde excluir ate abrir o menu`() = runComposeUiTest {
        card(360.dp, state())
        onNodeWithText("Questão 3").assertIsDisplayed()
        onNodeWithText("Prática").assertIsDisplayed()
        onAllNodesWithText("Excluir").assertCountEquals(0)
        onNodeWithContentDescription("Mais ações da questão 3").performClick()
        onNodeWithText("Mover para cima").assertIsDisplayed()
        onNodeWithText("Mover para baixo").assertIsDisplayed()
        onNodeWithText("Excluir").performClick()
        assertEquals(listOf("remove"), events)
    }

    @Test
    fun `primeira questao nao move para cima`() = runComposeUiTest {
        card(1280.dp, state(up = false))
        onNodeWithContentDescription("Mover questão 3 para cima").performClick()
        onNodeWithContentDescription("Mover questão 3 para baixo").performClick()
        assertEquals(listOf("down"), events)
    }

    @Test
    fun `dissertativa mostra o tipo`() = runComposeUiTest {
        card(360.dp, state(practical = false))
        onNodeWithText("Dissertativa").assertIsDisplayed()
    }

    @Test
    fun `digitar no enunciado avisa`() = runComposeUiTest {
        card(1280.dp, state())
        onNodeWithText("Explique").performTextInput("!")
        assertEquals(true, events.any { it.startsWith("texto:") && it.contains("!") })
    }

    @Test
    fun `sem imagem escolhe e mostra a dica`() = runComposeUiTest {
        card(360.dp, state())
        onNodeWithText("PNG ou JPEG, até 500 KB").assertIsDisplayed()
        onNodeWithText("Escolher imagem…").performClick()
        onAllNodesWithText("Remover").assertCountEquals(0)
        assertEquals(listOf("pickImage"), events)
    }

    @Test
    fun `erro da imagem aparece com o texto do estado`() = runComposeUiTest {
        card(360.dp, state(error = "A imagem passa de 500 KB."))
        onNodeWithText("A imagem passa de 500 KB.").assertIsDisplayed()
    }

    @Test
    fun `erro de imagem sem imagem oferece escolher e remover`() = runComposeUiTest {
        card(360.dp, state(error = "A imagem desta questão não foi encontrada. Escolha de novo."))
        onNodeWithText("Escolher imagem…").assertIsDisplayed()
        onNodeWithText("Remover").performClick()
        assertEquals(listOf("removeImage"), events)
    }

    @Test
    fun `com imagem troca e remove`() = runComposeUiTest {
        card(1280.dp, state(image = bitmap))
        onNodeWithText("foto.png · 12 KB").assertIsDisplayed()
        onAllNodesWithText("Escolher imagem…").assertCountEquals(0)
        onNodeWithText("Trocar").performClick()
        onNodeWithText("Remover").performClick()
        assertEquals(listOf("pickImage", "removeImage"), events)
    }

    @Test
    fun `sem projeto escolhe a pasta e mostra opcional`() = runComposeUiTest {
        card(360.dp, state())
        onNodeWithText("opcional").assertIsDisplayed()
        onNodeWithText("Escolher pasta do projeto…").performClick()
        assertEquals(listOf("pickProject"), events)
    }

    @Test
    fun `com projeto mostra o resumo troca e remove`() = runComposeUiTest {
        card(1280.dp, state(project = "4 arquivos · 12 KB"))
        onNodeWithText("4 arquivos · 12 KB").assertIsDisplayed()
        onNodeWithText("Trocar").performClick()
        onNodeWithText("Remover").performClick()
        assertEquals(listOf("pickProject", "removeProject"), events)
    }
}
