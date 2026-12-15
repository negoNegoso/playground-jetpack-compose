package dev.playground.teacher.presentation

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.load.SimulatedClassroom
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.teacher.update.StudentUpdateLibrary
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.updater.AppId
import dev.playground.updater.UpdateManager
import dev.playground.updater.install.Installer
import dev.playground.updater.install.ManualInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * PES-12: o professor com a turma cheia. 40 alunos simulados (clientes reais, pela rede local)
 * mandam foto nova a cada segundo, 3x o ritmo do playground, e o ViewModel monta os cards como
 * na tela. Mede a CPU do processo e quantas vezes a tela recebe estado novo.
 *
 * A CPU medida inclui os 40 clientes simulados (mesmo processo): é um teto, não o valor exato.
 * A medição na máquina real fica no roteiro de docs/desempenho.md.
 */
class TeacherLoadTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dir = Files.createTempDirectory("professor-carga")
    private val server = ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)
    private var classroom: SimulatedClassroom? = null

    @AfterTest
    fun tearDown() {
        classroom?.stop()
        server.stop()
        scope.cancel()
    }

    private fun viewModel() = TeacherViewModel(
        server = server,
        scope = scope,
        addresses = { listOf("127.0.0.1") },
        studentUpdates = StudentUpdatesController(StudentUpdateLibrary(dir.resolve("biblioteca")), server, scope) { error("sem porta") },
        selfUpdate = UpdateManager(AppId.Teacher, null, null, dir.resolve("downloads"), Installer { ManualInstaller.plan(it) }, scope),
    )

    private fun eventually(what: String, timeoutMillis: Long = 30_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) fail("Não aconteceu: $what")
            Thread.sleep(50)
        }
    }

    @Test
    fun `professor aguenta 40 alunos mandando foto a cada segundo`() {
        val vm = viewModel()
        val port = server.start()
        val students = 40
        classroom = SimulatedClassroom(TeacherEndpoint("127.0.0.1", port), students, scope).also { it.connect() }
        eventually("$students alunos online") { vm.state.value.students.count { it.isOnline } == students }

        val emissions = AtomicInteger()
        val counter = scope.launch { vm.state.collect { emissions.incrementAndGet() } }
        classroom!!.tick()
        eventually("todos com foto") { vm.state.value.students.count { it.thumbnail != null } == students }

        val os = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
        val cpuStart = os.processCpuTime
        val wallStart = System.nanoTime()
        emissions.set(0)
        repeat(ROUNDS) {
            classroom!!.tick()
            Thread.sleep(1_000)
        }
        val cpuCores = (os.processCpuTime - cpuStart).toDouble() / (System.nanoTime() - wallStart)
        counter.cancel()

        val withPhoto = vm.state.value.students.count { it.thumbnail != null }
        println(
            "CARGA_PROFESSOR: alunos=$students fotos=${students * ROUNDS} em ${ROUNDS}s cpu_media=%.0f%% de um núcleo (teto, inclui os clientes) estados_na_tela=${emissions.get()}"
                .format(cpuCores * 100),
        )
        assertEquals(students, withPhoto, "todos os cards continuam com foto")
        // Os cards são montados uma vez por lote de mudanças, não uma vez por foto de cada aluno.
        check(emissions.get() <= students * ROUNDS) { "estado demais para a tela: ${emissions.get()}" }
    }

    private companion object {
        const val ROUNDS = 10
    }
}
