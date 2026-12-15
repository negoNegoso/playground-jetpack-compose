package dev.playground.teacher.ui

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StudentCardActions
import dev.playground.designsystem.components.StudentCardUiState
import dev.playground.teacher.ui.components.StudentGrid
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * PES-12: repintura da grade do professor com a turma cheia. Com 40 alunos mandando foto a cada
 * poucos segundos, a lista de cards muda várias vezes por segundo; só o card que mudou pode ser
 * recomposto, senão a tela do professor redesenha a turma inteira a cada foto.
 *
 * Conta as recomposições de `StudentCard` pelo rastreador do Compose (o mesmo que o profiler usa).
 */
@OptIn(ExperimentalTestApi::class, InternalComposeTracingApi::class)
class StudentGridRepaintTest {
    private val cardCompositions = AtomicInteger()

    init {
        Composer.setTracer(
            object : CompositionTracer {
                override fun isTraceInProgress() = true
                override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                    if (info.startsWith("dev.playground.designsystem.components.StudentCard ")) cardCompositions.incrementAndGet()
                }
                override fun traceEventEnd() = Unit
            },
        )
    }

    @AfterTest
    fun tearDown() {
        Composer.setTracer(
            object : CompositionTracer {
                override fun isTraceInProgress() = false
                override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) = Unit
                override fun traceEventEnd() = Unit
            },
        )
    }

    private fun card(i: Int, live: String = "Preview das 10:00:00") = StudentCardUiState(
        id = "PC-%02d".format(i),
        title = "PC-%02d".format(i),
        subtitle = "aluno · Linux",
        statusText = "Compila · aula",
        statusTone = PillTone.Success,
        presenceText = "Conectado desde 10:00",
        isOnline = true,
        liveText = live,
    )

    @Test
    fun `foto nova de um aluno so recompoe o card dele`() = runComposeUiTest {
        var students by mutableStateOf(List(STUDENTS) { card(it) })
        setContent {
            AcademicTheme {
                StudentGrid(
                    students = students,
                    // Como na tela do professor: um objeto de ações novo a cada chamada.
                    actionsFor = { student -> FakeActions(student.id) },
                )
            }
        }
        waitForIdle()
        // A grade só desenha os cards visíveis; os 10 primeiros (os que mudam abaixo) sempre estão na tela.
        val visible = cardCompositions.get()
        check(visible >= 10) { "a janela de teste precisa mostrar ao menos 10 cards (mostrou $visible)" }

        // 10 fotos novas, cada uma de um aluno: a lista é montada de novo (como no ViewModel).
        cardCompositions.set(0)
        repeat(10) { round ->
            students = students.mapIndexed { i, old -> if (i == round) card(i, live = "Preview das 10:00:%02d".format(round + 1)) else old.copy() }
            waitForIdle()
        }
        println("REPINTURA: cards_recompostos=${cardCompositions.get()} em 10 fotos ($visible cards na tela, $STUDENTS alunos)")
        assertEquals(10, cardCompositions.get(), "cada foto nova recompõe só o card do aluno dela")
    }

    @Test
    fun `acoes do card usam o aluno mais recente`() = runComposeUiTest {
        val opened = mutableListOf<String>()
        var students by mutableStateOf(listOf(card(1)))
        setContent {
            AcademicTheme {
                StudentGrid(
                    students = students,
                    actionsFor = { student ->
                        object : FakeActions(student.id) {
                            override fun onOpen() {
                                opened += student.liveText.orEmpty()
                            }
                        }
                    },
                )
            }
        }
        students = listOf(card(1, live = "novo"))
        waitForIdle()
        // A ação resolve o aluno na hora do clique, não quando o card foi desenhado.
        onNodeWithText("PC-01").performClick()
        assertEquals(listOf("novo"), opened)
    }

    private open class FakeActions(val id: String) : StudentCardActions {
        override fun onDismiss() = Unit
        override fun onLowerHand() = Unit
        override fun onSendAnnouncement() = Unit
        override fun onSendAssignment() = Unit
        override fun onOpen() = Unit
    }

    private companion object {
        const val STUDENTS = 40
    }
}
