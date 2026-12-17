package dev.playground.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assumptions.assumeFalse
import java.awt.Component
import java.awt.Container
import java.awt.GraphicsEnvironment
import java.awt.event.HierarchyEvent
import javax.swing.SwingUtilities
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Bug da v2.0.1 (macOS): ao recolher o painel Preview, o desenho do preview continuava na tela,
 * por cima do Editor. O preview é um ComposePanel próprio, e no macOS a camada Metal dele fica
 * por cima da janela; ela só some se for escondida (o que força o macOS a aplicar a mudança) enquanto
 * o painel ainda está vivo. Sem isso, o descarte tira a camada sem aplicar e o último quadro fica.
 *
 * O teste confere a regra no Swing: ao sair da tela, cada componente do preview deixa de aparecer
 * enquanto ainda está ligado à janela (displayable). Precisa de tela: no Linux, `xvfb-run ./gradlew test`.
 */
class IsolatedPreviewHostDisposeTest {
    private var window: ComposeWindow? = null

    @AfterTest
    fun closeWindow() {
        SwingUtilities.invokeAndWait { window?.dispose() }
    }

    @Test
    fun `preview recolhido some da tela antes de ser descartado`() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de tela (use xvfb-run no Linux)")
        val showPreview = mutableStateOf(true)
        SwingUtilities.invokeAndWait {
            window = ComposeWindow().apply {
                setSize(600, 400)
                setContent {
                    if (showPreview.value) {
                        IsolatedPreviewHost(
                            content = { Box(Modifier.fillMaxSize().background(Color.Red)) },
                            onCrash = { throw it },
                        )
                    }
                }
                isVisible = true
            }
        }
        val panel = waitFor("o preview aparecer") { window?.let(::findPreviewPanel)?.takeIf { it.isShowing } }

        // Para cada componente do preview: quando deixou de aparecer, ainda estava ligado à janela?
        val hiddenWhileAlive = mutableMapOf<Component, Boolean>()
        SwingUtilities.invokeAndWait {
            panel.descendants().forEach { component ->
                component.addHierarchyListener { event ->
                    val showingChanged = event.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L
                    if (showingChanged && !component.isShowing) {
                        hiddenWhileAlive.putIfAbsent(component, component.isDisplayable)
                    }
                }
            }
        }

        SwingUtilities.invokeAndWait { showPreview.value = false }
        waitFor("o preview sair da janela") { panel.takeIf { !it.isDisplayable } }

        val leftBehind = hiddenWhileAlive.filterValues { alive -> !alive }.keys.map { it.javaClass.name }
        assertTrue(hiddenWhileAlive.isNotEmpty(), "nenhum componente do preview foi escondido")
        assertTrue(leftBehind.isEmpty(), "componentes descartados sem antes sumir da tela: $leftBehind")
    }

    private fun findPreviewPanel(root: Container): ComposePanel? =
        root.descendants().filterIsInstance<ComposePanel>().firstOrNull()

    private fun Component.descendants(): Sequence<Component> = sequence {
        if (this@descendants is Container) {
            components.forEach { child ->
                yield(child)
                yieldAll(child.descendants())
            }
        }
    }

    private fun <T : Any> waitFor(what: String, probe: () -> T?): T {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            var found: T? = null
            SwingUtilities.invokeAndWait { found = probe() }
            found?.let { return it }
            Thread.sleep(POLL_MS)
        }
        fail("tempo esgotado esperando $what")
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val POLL_MS = 50L
    }
}
