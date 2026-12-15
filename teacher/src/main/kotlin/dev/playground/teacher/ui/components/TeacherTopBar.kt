package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.AppTopBar
import dev.playground.designsystem.components.MenuOption
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StatusPill
import dev.playground.designsystem.components.UpdateBadge
import dev.playground.updater.UpdateNotice

/**
 * Cabeçalho do professor sobre a [AppTopBar]: aviso da última ação, atualização do app e contadores da turma.
 * A partir da largura Medium, aviso e atualização vão para o menu "⋮"; na Compact só "N online" fica
 * na linha e mãos levantadas e fora da rede descem para a segunda linha.
 */
@Composable
fun TeacherTopBar(
    onlineCount: Int,
    offlineCount: Int,
    raisedHandsCount: Int,
    notice: String?,
    selfUpdate: UpdateNotice?,
    onInstallSelfUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val online: @Composable () -> Unit = {
        StatusPill("$onlineCount online", if (onlineCount > 0) PillTone.Success else PillTone.Neutral, maxLines = 1)
    }
    val hasSecondRow = raisedHandsCount > 0 || offlineCount > 0
    AppTopBar(
        appName = "Playground Professor",
        modifier = modifier,
        overflow = { width ->
            if (width == WindowWidthClass.Expanded) {
                emptyList()
            } else {
                listOfNotNull(
                    notice?.let { MenuOption(it) {} },
                    selfUpdate?.let { updateOption(it, onInstallSelfUpdate) },
                )
            }
        },
        secondRow = if (hasSecondRow) {
            {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
                    verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs),
                ) { CountPills(raisedHandsCount, offlineCount, short = false) }
            }
        } else {
            null
        },
        content = { width ->
            when (width) {
                WindowWidthClass.Expanded -> notice?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        color = AcademicTheme.colors.brand,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                WindowWidthClass.Medium -> Unit
                WindowWidthClass.Compact -> online()
            }
        },
        actions = { width ->
            if (width == WindowWidthClass.Expanded) {
                selfUpdate?.let { UpdateBadge(it.text, it.actionLabel, onInstallSelfUpdate, details = it.details) }
            }
            if (width != WindowWidthClass.Compact) {
                online()
                CountPills(raisedHandsCount, offlineCount, short = width == WindowWidthClass.Medium)
            }
        },
    )
}

/** Mãos levantadas e fora da rede; [short] usa rótulos curtos ("2 mãos", "3 fora") na largura Medium. */
@Composable
private fun CountPills(raisedHandsCount: Int, offlineCount: Int, short: Boolean) {
    if (raisedHandsCount > 0) {
        val text = when {
            short -> if (raisedHandsCount == 1) "1 mão" else "$raisedHandsCount mãos"
            raisedHandsCount == 1 -> "1 mão levantada"
            else -> "$raisedHandsCount mãos levantadas"
        }
        StatusPill(text, PillTone.Warning, maxLines = 1)
    }
    if (offlineCount > 0) StatusPill(if (short) "$offlineCount fora" else "$offlineCount fora da rede", PillTone.Error, maxLines = 1)
}

/** Atualização do app no menu "⋮": com ação, "Atualizar e reiniciar" sob o texto da versão; sem ação, só informa. */
private fun updateOption(notice: UpdateNotice, onInstall: () -> Unit): MenuOption = when (val action = notice.actionLabel) {
    null -> MenuOption(notice.text, notice.details) {}
    else -> MenuOption(action, notice.text, onInstall)
}
