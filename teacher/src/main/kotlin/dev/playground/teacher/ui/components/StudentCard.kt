package dev.playground.teacher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.StatusPill
import dev.playground.teacher.presentation.StudentCardUiState

/** Ações de um card (padrão: só repassa para a tela). */
interface StudentCardActions {
    fun onDismiss()
    fun onLowerHand()
    fun onSendAnnouncement()
    fun onSendAssignment()

    /** Abre a tela do aluno (código, problemas e preview). */
    fun onOpen()
}

/**
 * Card de um computador. Fora da rede: borda vermelha e "Dispensar".
 * Mão levantada: borda amarela e "Atender".
 */
@Composable
fun StudentCard(student: StudentCardUiState, actions: StudentCardActions, modifier: Modifier = Modifier) {
    val colors = AcademicTheme.colors
    val border = when {
        !student.isOnline -> BorderStroke(2.dp, MaterialTheme.colorScheme.error)
        student.isHandRaised -> BorderStroke(2.dp, colors.warning)
        else -> BorderStroke(1.dp, colors.cardBorder)
    }
    Surface(
        onClick = actions::onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = border,
    ) {
        Column(Modifier.padding(AcademicTheme.spacing.stackMd), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    student.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (student.isOnline) CardMenu(actions)
            }
            Text(
                student.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (student.thumbnail != null || student.liveText != null) {
                PreviewThumbnail(student.thumbnail, student.liveText, Modifier.heightIn(max = 160.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(student.statusText, student.statusTone)
                if (student.isHandRaised) StatusPill("Mão levantada", PillTone.Warning)
                if (student.isOutdated) StatusPill("Versão antiga", PillTone.Warning)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    student.presenceText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (student.isOnline) colors.textMuted else MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                when {
                    !student.isOnline -> SecondaryButton(onClick = actions::onDismiss, size = ButtonSize.Small) {
                        Text("Dispensar", style = MaterialTheme.typography.labelMedium)
                    }
                    student.isHandRaised -> PrimaryButton(onClick = actions::onLowerHand, size = ButtonSize.Small) {
                        Text("Atender", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardMenu(actions: StudentCardActions) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SecondaryButton(onClick = { expanded = true }, size = ButtonSize.Small) {
            Text("Enviar ▾", style = MaterialTheme.typography.labelMedium)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Aviso para este aluno…") }, onClick = { expanded = false; actions.onSendAnnouncement() })
            DropdownMenuItem(text = { Text("Enunciado para este aluno…") }, onClick = { expanded = false; actions.onSendAssignment() })
        }
    }
}
