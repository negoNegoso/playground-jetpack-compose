package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.ExamQuestion
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/**
 * Guarda no disco as provas da sessão do professor, para o app fechar ou cair no meio da prova sem perdê-la:
 * ao reabrir, as provas continuam com o mesmo id, horário, alunos e comprovantes, e quem reconectar volta para elas.
 *
 * - O estado (sem as imagens) é regravado a cada mudança, numa thread própria e só a versão mais nova: quem chama
 *   (com o registro travado) nunca espera o disco. Gravação atômica, como em [dev.playground.classroom.storage.JsonListFile].
 * - As imagens de cada prova são gravadas uma vez, no início, numa pasta por prova.
 * - Os arquivos das entregas não entram aqui: já ficam em [ExamDeliveryStore]. Guarda só o comprovante.
 * - Só provas que começaram há menos de [maxAgeMillis] voltam; as outras são apagadas ao carregar.
 *
 * Falha de disco nunca afeta a prova: a gravação é tentada de novo na próxima mudança.
 */
@OptIn(ExperimentalPathApi::class)
class ExamSessionStore(
    private val dir: Path,
    private val maxAgeMillis: Long = MAX_AGE_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val stateFile = dir.resolve(STATE_FILE)
    private val imagesDir = dir.resolve(IMAGES_DIR)
    private val pending = AtomicReference<SavedExamSession?>(null)
    private val writer = Executors.newSingleThreadExecutor { Thread(it, "provas-em-andamento").apply { isDaemon = true } }

    /** Provas guardadas e recentes, com as imagens. Nulo se não há nada (ou o arquivo não pôde ser lido). */
    fun load(): RestoredExamSession? = runCatching {
        if (!Files.exists(stateFile)) return null
        val saved = ClassroomProtocol.json.decodeFromString(SavedExamSession.serializer(), Files.readString(stateFile))
        val now = clock()
        val runs = saved.runs.filter { now - it.startedAtMillis in 0..maxAgeMillis }.map { it.toRun(readImages(it.id, it.imageIds)) }
        val keptIds = runs.mapTo(mutableSetOf()) { it.id }
        deleteImagesExcept(keptIds)
        val assigned = saved.assigned.mapValues { (_, ids) -> ids.filterTo(mutableSetOf()) { it in keptIds } }.filterValues { it.isNotEmpty() }
        RestoredExamSession(runs, assigned).takeIf { runs.isNotEmpty() }
    }.getOrNull()

    /** Grava as imagens da prova [runId] (uma vez, no início). Falso se o disco recusou. */
    fun saveImages(runId: String, images: Map<String, ByteArray>): Boolean = runCatching {
        val folder = imagesDir.resolve(safeId(runId))
        Files.createDirectories(folder)
        images.forEach { (id, bytes) -> Files.write(folder.resolve(safeId(id)), bytes) }
    }.isSuccess

    /** Agenda a gravação de [runs] e [assigned]. Várias chamadas seguidas gravam só a última. */
    fun save(runs: List<ExamRun>, assigned: Map<String, Set<String>>) {
        val session = SavedExamSession(runs.map(SavedExamRun::from), assigned.mapValues { it.value.toSet() })
        if (pending.getAndSet(session) == null) writer.execute(::flush)
    }

    /** Espera a gravação pendente, no máximo [timeoutMillis] (ao fechar o app e nos testes). */
    fun awaitWrites(timeoutMillis: Long = 5_000) {
        runCatching { writer.submit {}.get(timeoutMillis, TimeUnit.MILLISECONDS) }
    }

    private fun flush() {
        val session = pending.getAndSet(null) ?: return
        runCatching {
            Files.createDirectories(dir)
            val temp = stateFile.resolveSibling("$STATE_FILE.tmp")
            Files.writeString(temp, ClassroomProtocol.json.encodeToString(SavedExamSession.serializer(), session))
            Files.move(temp, stateFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
    }

    private fun readImages(runId: String, ids: List<String>): Map<String, ByteArray> {
        val folder = imagesDir.resolve(safeId(runId))
        return ids.mapNotNull { id ->
            runCatching { id to Files.readAllBytes(folder.resolve(safeId(id))) }.getOrNull()
        }.toMap()
    }

    private fun deleteImagesExcept(keep: Set<String>) {
        if (!imagesDir.isDirectory()) return
        imagesDir.listDirectoryEntries().filter { it.name !in keep.map(::safeId) }.forEach { runCatching { it.deleteRecursively() } }
    }

    /** Ids vêm do próprio professor, mas viram nome de arquivo: só letras, números e hífen. */
    private fun safeId(id: String): String = id.filter { it.isLetterOrDigit() || it == '-' }.ifEmpty { "_" }

    companion object {
        /** Provas mais antigas que isso não voltam: a maior prova tem 6 h, mais prorrogações e entregas atrasadas. */
        const val MAX_AGE_MILLIS = 24 * 60 * 60 * 1000L
        private const val STATE_FILE = "provas.json"
        private const val IMAGES_DIR = "imagens"
    }
}

/** O que volta do disco: as provas e em quais cada computador entrou. */
data class RestoredExamSession(val runs: List<ExamRun>, val assigned: Map<String, Set<String>>)

@Serializable
internal data class SavedExamSession(val runs: List<SavedExamRun>, val assigned: Map<String, Set<String>>)

@Serializable
internal data class SavedExamRun(
    val id: String,
    val title: String,
    val questions: List<ExamQuestion>,
    val imageIds: List<String>,
    val startedAtMillis: Long,
    val endsAtMillis: Long?,
    val ended: Boolean,
    val endedAtMillis: Long?,
    val deliveries: Map<String, SavedDelivery>,
    val target: SavedTarget,
) {
    fun toRun(images: Map<String, ByteArray>) = ExamRun(
        id = id,
        title = title,
        // Imagem que não voltou do disco: a questão fica sem imagem (o aluno vê o aviso de imagem indisponível).
        questions = questions.map { q ->
            when (q) {
                is ExamQuestion.Essay -> q.copy(imageId = q.imageId?.takeIf { it in images })
                is ExamQuestion.Practical -> q.copy(imageId = q.imageId?.takeIf { it in images })
            }
        },
        images = images,
        startedAtMillis = startedAtMillis,
        endsAtMillis = endsAtMillis,
        ended = ended,
        endedAtMillis = endedAtMillis,
        deliveries = deliveries.mapValues { it.value.toDelivery() },
        target = target.toTarget(),
    )

    companion object {
        fun from(run: ExamRun) = SavedExamRun(
            id = run.id,
            title = run.title,
            questions = run.questions,
            imageIds = run.images.keys.toList(),
            startedAtMillis = run.startedAtMillis,
            endsAtMillis = run.endsAtMillis,
            ended = run.ended,
            endedAtMillis = run.endedAtMillis,
            deliveries = run.deliveries.mapValues { SavedDelivery.from(it.value) },
            target = SavedTarget.from(run.target),
        )
    }
}

@Serializable
internal data class SavedDelivery(
    val code: String,
    val submittedAtMillis: Long,
    val receivedAtMillis: Long,
    val lateByNetwork: Boolean,
    val droppedFiles: Int,
    val fileCount: Int,
) {
    fun toDelivery() = Delivery(emptyMap(), code, submittedAtMillis, receivedAtMillis, lateByNetwork, droppedFiles, fileCount)

    companion object {
        fun from(delivery: Delivery) = SavedDelivery(
            delivery.code,
            delivery.submittedAtMillis,
            delivery.receivedAtMillis,
            delivery.lateByNetwork,
            delivery.droppedFiles,
            delivery.fileCount,
        )
    }
}

@Serializable
internal sealed interface SavedTarget {
    @Serializable
    @SerialName("todos")
    data object All : SavedTarget

    @Serializable
    @SerialName("semestre")
    data class Semester(val semesterId: String) : SavedTarget

    @Serializable
    @SerialName("computadores")
    data class Computers(val names: Set<String>) : SavedTarget

    fun toTarget(): ExamTarget = when (this) {
        All -> ExamTarget.AllFree
        is Semester -> ExamTarget.Semester(semesterId)
        is Computers -> ExamTarget.Computers(names)
    }

    companion object {
        fun from(target: ExamTarget): SavedTarget = when (target) {
            ExamTarget.AllFree -> All
            is ExamTarget.Semester -> Semester(target.semesterId)
            is ExamTarget.Computers -> Computers(target.names)
        }
    }
}
