package dev.playground.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.app.presentation.LibrariesUiState
import dev.playground.app.presentation.ProjectLibraries
import dev.playground.app.ui.components.LibrariesContent
import dev.playground.designsystem.AcademicTheme
import dev.playground.engine.dependencies.LibraryCatalog
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class LibrariesDialogTest {
    private val events = mutableListOf<String>()
    private val icons = LibraryCatalog.materialIconsExtended

    private fun dialog(buildScript: String?) = LibrariesUiState("aula3", ProjectLibraries.rows(buildScript))

    @Test
    fun janelaGrandeAdicionaIcones() = runComposeUiTest {
        setContent {
            AcademicTheme {
                Box(Modifier.size(1280.dp, 800.dp)) {
                    LibrariesContent(dialog(null), onAdd = { events += "add:$it" }, onRemove = {}, onDismiss = { events += "fechar" })
                }
            }
        }
        onNodeWithText("aula3 · build.gradle.kts").assertExists()
        onNodeWithText("Adicionar").performClick()
        onNodeWithText("Fechar").performClick()
        assertEquals(listOf("add:${icons.id}", "fechar"), events)
    }

    @Test
    fun janelaPequenaRolaAteAUltimaBibliotecaERemove() = runComposeUiTest {
        setContent {
            AcademicTheme {
                Box(Modifier.size(360.dp, 480.dp)) {
                    LibrariesContent(
                        dialog("dependencies { ${icons.declaration} }"),
                        onAdd = {},
                        onRemove = { events += "remove:$it" },
                        onDismiss = {},
                    )
                }
            }
        }
        onNodeWithText("Kotlin Datetime").performScrollTo().assertExists()
        onNodeWithText("Remover").performScrollTo().performClick()
        assertEquals(listOf("remove:${icons.id}"), events)
    }
}
