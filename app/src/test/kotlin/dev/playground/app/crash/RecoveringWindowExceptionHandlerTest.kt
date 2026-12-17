package dev.playground.app.crash

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.WindowExceptionHandler
import java.nio.file.Files
import kotlin.io.path.listDirectoryEntries
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalComposeUiApi::class)
class RecoveringWindowExceptionHandlerTest {

    @Test
    fun `erro da janela grava o trabalho antes do aviso padrao`() {
        val events = mutableListOf<String>()
        val logs = Files.createTempDirectory("erros")
        val recovery = CrashRecovery(logs).apply { onSaveNow { events += "salvou" } }
        val fallback = WindowExceptionHandler { events += "aviso: ${it.message}" }

        recoveringWindowExceptionHandler(recovery, fallback).onException(IllegalStateException("boom"))

        assertEquals(listOf("salvou", "aviso: boom"), events)
        assertEquals(1, logs.listDirectoryEntries().size)
    }
}
