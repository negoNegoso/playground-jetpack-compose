package dev.playground.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass

/** Uma aba da tela da prova: uma questão. */
@Immutable
data class QuestionTabUiState(
    /** Nome da questão, ex.: "Questão 1". */
    val label: String,
    /** Tipo da questão: "Dissertativa" ou "Prática". */
    val kindLabel: String,
    /** O aluno já respondeu (texto na dissertativa ou código mexido na prática). */
    val answered: Boolean,
)

private const val ANSWERED = "respondida"
private const val NOT_ANSWERED = "sem resposta"
private const val ANSWERED_MARK = "✓"

/** Descrição para leitores de tela (e testes) do seletor de questão em janela estreita. */
const val QUESTION_SELECTOR_DESCRIPTION = "Escolher questão"

/**
 * Abas das questões da prova. A aba [selected] fica em vermelho com um traço embaixo; a
 * respondida ganha um "✓" e a descrição "respondida" para leitores de tela.
 * Em largura [WindowWidthClass.Compact] (até [AcademicBreakpoints.CompactMax]) as abas viram
 * uma lista de seleção: "Questão 1 de 3 · Dissertativa ▾".
 */
@Composable
fun ExamQuestionTabs(
    tabs: List<QuestionTabUiState>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (AcademicBreakpoints.widthClassOf(maxWidth) == WindowWidthClass.Compact) {
            QuestionSelector(tabs, selected, onSelect)
        } else {
            QuestionTabRow(tabs, selected, onSelect)
        }
    }
}

@Composable
private fun QuestionTabRow(tabs: List<QuestionTabUiState>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(AcademicSizes.tabBarHeight).horizontalScroll(rememberScrollState())
                .padding(horizontal = AcademicTheme.spacing.stackSm),
        ) {
            tabs.forEachIndexed { index, tab -> QuestionTab(tab, index == selected) { onSelect(index) } }
        }
        HorizontalDivider(color = AcademicTheme.colors.divider)
    }
}

@Composable
private fun QuestionTab(tab: QuestionTabUiState, isActive: Boolean, onClick: () -> Unit) {
    val extra = AcademicTheme.colors
    Box(
        Modifier.clickable(onClick = onClick).semantics(mergeDescendants = true) {
            contentDescription = "${tab.label} · ${tab.kindLabel}"
            stateDescription = if (tab.answered) ANSWERED else NOT_ANSWERED
            role = Role.Tab
            selected = isActive
        },
    ) {
        Row(
            Modifier.padding(horizontal = AcademicTheme.spacing.listRowComfortable).height(AcademicSizes.tabBarHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs),
        ) {
            Text(tab.label, style = MaterialTheme.typography.labelLarge, color = if (isActive) extra.brand else extra.text)
            Text(tab.kindLabel, style = MaterialTheme.typography.labelMedium, color = extra.textMuted)
            if (tab.answered) Text(ANSWERED_MARK, style = MaterialTheme.typography.labelLarge, color = extra.success)
        }
        if (isActive) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = AcademicTheme.spacing.stackSm).height(AcademicSizes.tabIndicator)
                    .background(extra.brand, MaterialTheme.shapes.extraSmall),
            )
        }
    }
}

/** Janela estreita: um botão com a questão atual que abre a lista de todas. */
@Composable
private fun QuestionSelector(tabs: List<QuestionTabUiState>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val current = tabs.getOrNull(selected)
    Box(Modifier.fillMaxWidth()) {
        SecondaryButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = QUESTION_SELECTOR_DESCRIPTION
                if (current != null) stateDescription = if (current.answered) ANSWERED else NOT_ANSWERED
            },
        ) {
            val title = current?.let { "${it.label} de ${tabs.size} · ${it.kindLabel}" }.orEmpty()
            Text(
                title + if (current?.answered == true) "  $ANSWERED_MARK" else "",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("▾", style = MaterialTheme.typography.labelLarge)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            tabs.forEachIndexed { index, tab ->
                DropdownMenuItem(
                    text = {
                        Column(Modifier.padding(vertical = AcademicTheme.spacing.stackXs)) {
                            val color = if (index == selected) AcademicTheme.colors.brand else AcademicTheme.colors.text
                            Text(tab.label, style = MaterialTheme.typography.labelLarge, color = color)
                            Text(
                                if (tab.answered) "${tab.kindLabel} · $ANSWERED" else tab.kindLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = AcademicTheme.colors.textMuted,
                            )
                        }
                    },
                    onClick = { expanded = false; onSelect(index) },
                )
            }
        }
    }
}
