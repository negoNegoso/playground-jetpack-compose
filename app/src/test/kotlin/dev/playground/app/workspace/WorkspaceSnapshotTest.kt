package dev.playground.app.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WorkspaceSnapshotTest {

    private val snapshot = WorkspaceSnapshot(
        mapOf(
            "aula/Main.kt" to "",
            "aula/build.gradle.kts" to "raiz do projeto",
            "aula/telas/build.gradle.kts" to "subpasta",
            "outra/Main.kt" to "",
            "Solto.kt" to "",
            "build.gradle.kts" to "raiz do workspace",
        ),
    )

    @Test
    fun `build gradle kts vem da raiz do projeto do arquivo`() {
        assertEquals("raiz do projeto", snapshot.buildScript("aula/telas/Inicio.kt"))
        assertEquals("raiz do workspace", snapshot.buildScript("Solto.kt"))
    }

    @Test
    fun `projeto sem build gradle kts devolve null`() {
        assertNull(snapshot.buildScript("outra/Main.kt"))
    }
}
