package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.StudentCard
import dev.playground.designsystem.components.StudentCardActions
import dev.playground.designsystem.components.StudentCardUiState

/**
 * Grade de cards, um por computador. [actionsFor] monta as ações de cada card.
 *
 * Com a turma cheia, a lista muda a cada foto que chega; cada card recebe ações com a mesma
 * identidade entre recomposições (ver [rememberCardActions]) para só o card que mudou ser redesenhado.
 */
@Composable
fun StudentGrid(
    students: List<StudentCardUiState>,
    actionsFor: (StudentCardUiState) -> StudentCardActions,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    if (students.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Nenhum playground conectado ainda.",
                style = MaterialTheme.typography.bodyMedium,
                color = AcademicTheme.colors.textMuted,
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = AcademicSizes.studentCardMinWidth),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(spacing.stackMd),
        horizontalArrangement = Arrangement.spacedBy(spacing.stackMd),
        verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
    ) {
        items(students, key = { it.id }) { student ->
            StudentCard(student, rememberCardActions(student, actionsFor))
        }
    }
}

/**
 * Ações estáveis de um card (padrão Proxy): o objeto é o mesmo enquanto o card existir e, a cada
 * clique, pede a [actionsFor] as ações do aluno mais recente. Sem isso, um objeto novo por
 * recomposição faria o Compose redesenhar todos os cards da tela a cada foto de qualquer aluno (PES-12).
 */
@Composable
private fun rememberCardActions(
    student: StudentCardUiState,
    actionsFor: (StudentCardUiState) -> StudentCardActions,
): StudentCardActions {
    val latestStudent by rememberUpdatedState(student)
    val latestActionsFor by rememberUpdatedState(actionsFor)
    return remember { CardActionsProxy { latestActionsFor(latestStudent) } }
}

/** Repassa cada ação para as ações atuais do card, resolvidas na hora do clique. */
private class CardActionsProxy(private val current: () -> StudentCardActions) : StudentCardActions {
    override fun onDismiss() = current().onDismiss()
    override fun onLowerHand() = current().onLowerHand()
    override fun onSendAnnouncement() = current().onSendAnnouncement()
    override fun onSendAssignment() = current().onSendAssignment()
    override fun onOpen() = current().onOpen()
    override fun onChangeSemester() = current().onChangeSemester()
}
