package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LibraryRowTest {
    private val events = mutableListOf<String>()

    private fun ComposeUiTest.row(status: LibraryRowStatus, width: Dp = 600.dp) = setContent {
        AcademicTheme {
            Box(Modifier.width(width)) {
                LibraryRow(
                    LibraryRowUiState("icons", "Material Icons Extended", "grupo:icons:1.7.3", "Ícones.", status),
                    onAdd = { events += "add" },
                    onRemove = { events += "remove" },
                )
            }
        }
    }

    @Test
    fun `incluida so mostra a etiqueta`() = runComposeUiTest {
        row(LibraryRowStatus.Included)
        onNodeWithText("Incluída").assertIsDisplayed()
        onAllNodesWithText("Adicionar").assertCountEquals(0)
        onAllNodesWithText("Remover").assertCountEquals(0)
    }

    @Test
    fun `disponivel adiciona`() = runComposeUiTest {
        row(LibraryRowStatus.Available)
        onNodeWithText("Adicionar").performClick()
        assertEquals(listOf("add"), events)
    }

    @Test
    fun `adicionada mostra etiqueta e remove`() = runComposeUiTest {
        row(LibraryRowStatus.Added)
        onNodeWithText("Adicionada").assertIsDisplayed()
        onNodeWithText("Remover").performClick()
        assertEquals(listOf("remove"), events)
    }

    @Test
    fun `larga poe o botao ao lado do nome`() = runComposeUiTest {
        row(LibraryRowStatus.Available, 600.dp)
        val name = onNodeWithText("Material Icons Extended").getBoundsInRoot()
        val button = onNodeWithText("Adicionar").getBoundsInRoot()
        assertTrue(button.top < name.bottom, "botão deveria estar na mesma faixa do nome")
    }

    @Test
    fun `estreita poe o botao embaixo do texto`() = runComposeUiTest {
        row(LibraryRowStatus.Available, 320.dp)
        val description = onNodeWithText("Ícones.").getBoundsInRoot()
        val button = onNodeWithText("Adicionar").getBoundsInRoot()
        assertTrue(button.top >= description.bottom, "botão deveria descer para baixo da descrição")
        onNodeWithText("Adicionar").assertIsDisplayed()
    }
}
