package dev.playground.classroom.load

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.student.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/**
 * Simula uma turma cheia contra um Playground Professor de verdade, para medir a CPU e a
 * repintura do professor numa máquina real (PES-12). Ver docs/desempenho.md.
 *
 * Uso: `./gradlew :classroom:simularTurma -Pprofessor=192.168.0.10 -Palunos=40 -Pminutos=5`
 */
fun main(args: Array<String>) = runBlocking {
    val endpoint = args.getOrNull(0)?.let(TeacherEndpoint::parse)
        ?: error("Informe o endereço do professor (ex.: 192.168.0.10)")
    val students = args.getOrNull(1)?.toIntOrNull() ?: 40
    val minutes = args.getOrNull(2)?.toIntOrNull() ?: 5
    val intervalMillis = args.getOrNull(3)?.toLongOrNull() ?: 3_000L

    val classroom = SimulatedClassroom(endpoint, students, CoroutineScope(SupervisorJob() + Dispatchers.Default))
    classroom.connect()
    println("Turma simulada: $students alunos em ${endpoint.host}:${endpoint.port}, foto nova a cada $intervalMillis ms por $minutes min.")
    val rounds = minutes * 60_000L / intervalMillis
    for (round in 1..rounds) {
        delay(intervalMillis)
        classroom.tick()
        val connected = classroom.clients.count { it.state.value is ConnectionState.Connected }
        if (round % 10 == 0L) println("rodada $round/$rounds: $connected/$students conectados")
    }
    classroom.stop()
    println("Fim da simulação.")
}
