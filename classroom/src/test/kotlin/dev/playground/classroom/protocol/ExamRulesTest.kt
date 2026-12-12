package dev.playground.classroom.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertNotEquals

class ExamRulesTest {
    @Test
    fun restanteSegueOFimDoProfessor() {
        // Prova termina em 300 s do professor; o aluno já viu 100 s desde que recebeu.
        assertEquals(200_000L, ExamClock.remainingMillis(endsAtMillis = 300_000L, serverNowMillis = 0L, localElapsedMillis = 100_000L))
    }

    @Test
    fun restanteNuncaFicaNegativo() {
        assertEquals(0L, ExamClock.remainingMillis(endsAtMillis = 300_000L, serverNowMillis = 0L, localElapsedMillis = 999_000L))
    }

    @Test
    fun semHorarioNaoHaRestante() {
        assertNull(ExamClock.remainingMillis(endsAtMillis = null, serverNowMillis = 0L, localElapsedMillis = 1L))
    }

    @Test
    fun codigoDoComprovanteTemSeisCaracteresEstaveis() {
        val files = mapOf("Main.kt" to "fun main() {}")
        val code = ReceiptCode.of(files)
        assertEquals(6, code.length)
        assertEquals(code, ReceiptCode.of(files))
        assertNotEquals(code, ReceiptCode.of(mapOf("Main.kt" to "fun main() { println() }")))
        kotlin.test.assertTrue(code.all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" })
    }

    @Test
    fun pastaDeComputadorRepetidoGanhaSufixo() {
        assertEquals("PC-01", FolderNames.uniqueFolder(emptySet(), "PC-01"))
        assertEquals("PC-01-2", FolderNames.uniqueFolder(setOf("PC-01"), "PC-01"))
        assertEquals("PC-01-3", FolderNames.uniqueFolder(setOf("PC-01", "pc-01-2"), "PC-01"))
    }
}
