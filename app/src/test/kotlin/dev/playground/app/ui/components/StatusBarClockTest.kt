package dev.playground.app.ui.components

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class StatusBarClockTest {
    @Test
    fun `formata com dois digitos em 24 horas`() {
        assertEquals("09:05", formatStatusBarTime(LocalTime.of(9, 5)))
    }

    @Test
    fun `ignora os segundos`() {
        assertEquals("23:59", formatStatusBarTime(LocalTime.of(23, 59, 59)))
    }

    @Test
    fun `espera ate o proximo minuto cheio`() {
        assertEquals(60_000L, millisUntilNextMinute(LocalTime.of(10, 0, 0)))
        assertEquals(1_500L, millisUntilNextMinute(LocalTime.of(10, 0, 58, 500_000_000)))
    }
}
