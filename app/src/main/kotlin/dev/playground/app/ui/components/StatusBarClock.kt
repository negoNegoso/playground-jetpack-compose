package dev.playground.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val STATUS_BAR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** Hora da barra de status da moldura do preview: "HH:mm", 24 horas, sem segundos. */
fun formatStatusBarTime(time: LocalTime): String = time.format(STATUS_BAR_FORMAT)

/** Quanto falta, em milissegundos, para o próximo minuto cheio depois de [time]. */
internal fun millisUntilNextMinute(time: LocalTime): Long {
    val intoMinute = time.second * MILLIS_PER_SECOND + time.nano / NANOS_PER_MILLI
    return MILLIS_PER_MINUTE - intoMinute
}

/**
 * Hora atual para a barra de status, atualizada na virada de cada minuto.
 * Só o texto da hora muda; o app do aluno ao lado não é recomposto.
 */
@Composable
fun rememberStatusBarTime(clock: Clock = Clock.systemDefaultZone()): State<String> {
    val text = remember(clock) { mutableStateOf(formatStatusBarTime(LocalTime.now(clock))) }
    LaunchedEffect(clock) {
        while (true) {
            delay(millisUntilNextMinute(LocalTime.now(clock)))
            text.value = formatStatusBarTime(LocalTime.now(clock))
        }
    }
    return text
}

private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_MINUTE = 60_000L
private const val NANOS_PER_MILLI = 1_000_000L
