package dev.playground.classroom.teacher

import kotlinx.serialization.builtins.serializer
import java.nio.file.Files
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JsonListFileTest {
    private val dir = Files.createTempDirectory("jsonlist")
    private val file = dir.resolve("itens.json")
    private val store = JsonListFile(file, String.serializer())

    @Test
    fun gravaELeAMesmaLista() {
        store.write(listOf("a", "b"))
        assertEquals(listOf("a", "b"), store.read())
    }

    @Test
    fun gravacaoNaoDeixaArquivoTemporario() {
        store.write(listOf("a"))
        assertFalse(Files.list(dir).anyMatch { it.fileName.toString().endsWith(".tmp") })
    }

    @Test
    fun arquivoCorrompidoEhGuardadoAntesDeVoltarVazio() {
        file.writeText("{isto não é json")
        assertEquals(emptyList(), store.read())
        val backup = dir.resolve("itens.json.corrompido")
        assertTrue(backup.exists(), "cópia do arquivo corrompido não foi guardada")
        assertEquals("{isto não é json", backup.readText())
    }
}
