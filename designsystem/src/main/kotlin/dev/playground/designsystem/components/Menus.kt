package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.playground.designsystem.AcademicTheme

/** Item de um menu suspenso: rótulo, descrição opcional e ação. */
data class MenuOption(val title: String, val description: String? = null, val onClick: () -> Unit)

/** Estilo do botão que abre um menu. */
enum class MenuButtonStyle { Primary, Secondary }

/** Botão com rótulo e "▾" que abre um menu com [options] (ex.: Exportar, Exemplos). */
@Composable
fun MenuButton(
    label: String,
    options: List<MenuOption>,
    modifier: Modifier = Modifier,
    style: MenuButtonStyle = MenuButtonStyle.Secondary,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        val content: @Composable () -> Unit = { Text("$label  ▾", style = MaterialTheme.typography.labelLarge) }
        when (style) {
            MenuButtonStyle.Primary -> PrimaryButton(onClick = { expanded = true }) { content() }
            MenuButtonStyle.Secondary -> SecondaryButton(onClick = { expanded = true }) { content() }
        }
        OptionsMenu(expanded, options, onDismiss = { expanded = false })
    }
}

/** Botão "⋮" (Mais ações) que abre um menu com [options]; usado pela [AppTopBar] em janela estreita. [description] é o texto para leitores de tela. */
@Composable
fun OverflowMenuButton(
    options: List<MenuOption>,
    modifier: Modifier = Modifier,
    description: String = OVERFLOW_DESCRIPTION,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        SecondaryButton(
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = description },
        ) {
            Text("⋮", style = MaterialTheme.typography.labelLarge)
        }
        OptionsMenu(expanded, options, onDismiss = { expanded = false })
    }
}

/** Descrição do botão "⋮" para leitores de tela (e para os testes acharem o botão). */
const val OVERFLOW_DESCRIPTION = "Mais ações"

@Composable
private fun OptionsMenu(expanded: Boolean, options: List<MenuOption>, onDismiss: () -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        options.forEach { option ->
            DropdownMenuItem(
                text = {
                    Column(Modifier.padding(vertical = AcademicTheme.spacing.stackXs)) {
                        Text(option.title, style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.text)
                        option.description?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
                        }
                    }
                },
                onClick = { onDismiss(); option.onClick() },
            )
        }
    }
}
