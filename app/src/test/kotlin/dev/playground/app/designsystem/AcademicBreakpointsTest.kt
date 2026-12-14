package dev.playground.app.designsystem

import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.WindowWidthClass
import kotlin.test.Test
import kotlin.test.assertEquals

class AcademicBreakpointsTest {
    @Test
    fun `janela estreita, média e larga caem nas classes certas`() {
        assertEquals(WindowWidthClass.Compact, AcademicBreakpoints.widthClassOf(360.dp))
        assertEquals(WindowWidthClass.Compact, AcademicBreakpoints.widthClassOf(600.dp))
        assertEquals(WindowWidthClass.Medium, AcademicBreakpoints.widthClassOf(601.dp))
        assertEquals(WindowWidthClass.Medium, AcademicBreakpoints.widthClassOf(720.dp))
        assertEquals(WindowWidthClass.Medium, AcademicBreakpoints.widthClassOf(840.dp))
        assertEquals(WindowWidthClass.Expanded, AcademicBreakpoints.widthClassOf(841.dp))
        assertEquals(WindowWidthClass.Expanded, AcademicBreakpoints.widthClassOf(1280.dp))
    }
}
