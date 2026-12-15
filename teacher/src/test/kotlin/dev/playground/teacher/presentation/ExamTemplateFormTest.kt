package dev.playground.teacher.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamTemplateFormTest {
    @Test
    fun tituloVazioNaoSalva() {
        val r = ExamTemplateForm.validate(title = "  ", timed = false, minutesText = "", hasFiles = true)
        assertFalse(r.canSave)
        assertEquals("O título da prova não pode ficar vazio.", r.titleError)
    }

    @Test
    fun comHorarioAbaixoDoMinimoMostraErro() {
        val r = ExamTemplateForm.validate(title = "Prova 1", timed = true, minutesText = "4", hasFiles = true)
        assertFalse(r.canSave)
        assertEquals("Entre 5 minutos e 6 horas.", r.durationError)
    }

    @Test
    fun comHorarioValidoDevolveOsMinutos() {
        val r = ExamTemplateForm.validate(title = "Prova 1", timed = true, minutesText = "60", hasFiles = true)
        assertTrue(r.canSave)
        assertEquals(60, r.durationMinutes)
    }

    @Test
    fun semHorarioNaoTemDuracao() {
        val r = ExamTemplateForm.validate(title = "Prova livre", timed = false, minutesText = "999", hasFiles = true)
        assertTrue(r.canSave)
        assertNull(r.durationMinutes)
    }

    @Test
    fun novaProvaSemArquivosNaoSalva() {
        val r = ExamTemplateForm.validate(title = "Prova 1", timed = false, minutesText = "", hasFiles = false)
        assertFalse(r.canSave)
        assertEquals("Escolha a pasta do enunciado.", r.filesError)
    }
}
