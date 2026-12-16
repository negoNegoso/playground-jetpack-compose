package dev.playground.app.exam

import dev.playground.classroom.storage.JsonListFile
import kotlinx.serialization.Serializable
import java.nio.file.Path

/**
 * Pastas de uma prova no workspace do aluno.
 *
 * @property examId prova a que as pastas pertencem.
 * @property answers pasta das respostas dissertativas (`questao-N.md`).
 * @property projects pasta de cada questão prática, pelo número da questão (começa em 1).
 * @property essays números das questões dissertativas (começam em 1): só os `questao-N.md` delas vão na entrega.
 */
@Serializable
data class ExamFolders(val examId: String, val answers: String, val projects: Map<Int, String>, val essays: Set<Int> = emptySet())

/**
 * Guarda no disco as pastas de cada prova, para o app que fechou no meio da prova reabrir as mesmas
 * pastas. Nunca lança: arquivo corrompido vira lista vazia e gravação recusada fica só na memória.
 */
class ExamFolderStore(file: Path) {
    private val storage = JsonListFile(file, ExamFolders.serializer())

    /** Cópia em memória: vale mesmo se o disco recusar a gravação. */
    private val entries: MutableList<ExamFolders> by lazy { runCatching { storage.read() }.getOrDefault(emptyList()).toMutableList() }

    /** Pastas guardadas da prova [examId], ou nulo se a prova nunca abriu aqui. */
    @Synchronized
    fun get(examId: String): ExamFolders? = entries.lastOrNull { it.examId == examId }

    /** Guarda [folders] no lugar do que havia para a mesma prova. Só as últimas provas ficam guardadas. */
    @Synchronized
    fun put(folders: ExamFolders) {
        entries.removeAll { it.examId == folders.examId }
        entries += folders
        while (entries.size > MAX_EXAMS) entries.removeAt(0)
        runCatching { storage.write(entries.toList()) }
    }

    private companion object {
        /** Provas antigas não interessam: a lista não cresce para sempre. */
        const val MAX_EXAMS = 20
    }
}
