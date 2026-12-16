package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ExamQuestionRules
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Path
import java.util.UUID

/**
 * Prova cadastrada (regra P1): título, questões e tipo de horário. Aplicar cria uma prova nova em
 * [ExamRegistry]; editar aqui não mexe em aplicações que já estão rodando (regra P3).
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ExamTemplate(
    val id: String,
    val title: String,
    val questions: List<ExamQuestion> = emptyList(),
    /** Nulo: prova sem horário. */
    val durationMinutes: Int?,
    /** Só para ler o formato antigo; nunca gravado de novo. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("files") val legacyFiles: Map<String, String>? = null,
) {
    /** Verdadeiro quando as questões cumprem as regras de composição e tamanho. */
    val isComplete: Boolean get() = ExamQuestionRules.problems(questions).isEmpty()

    /**
     * Arquivos da prova no formato antigo (um enunciado e uma pasta de projeto por questão), provisório até o
     * protocolo v6 levar as questões: `questao-N.md` com o enunciado e `questao-N/<arquivo>` para cada
     * arquivo do projeto da questão N (a contagem começa em 1).
     */
    fun flattenedFiles(): Map<String, String> = buildMap {
        questions.forEachIndexed { index, question ->
            val n = index + 1
            put("questao-$n.md", question.statement)
            question.project.forEach { (path, content) -> put("questao-$n/$path", content) }
        }
    }
}

/**
 * Provas cadastradas do professor, guardadas em um arquivo JSON, com as imagens em [images].
 * Falha de disco nunca lança para fora. Só provas completas são gravadas; o formato antigo (só arquivos)
 * é convertido ao ler e fica incompleto até o professor revisar.
 */
class ExamTemplateStore internal constructor(
    private val storage: JsonListFile<ExamTemplate>,
    private val images: ExamImageStore,
) {
    private val lock = Any()

    /** Guarda as provas em [file], com as imagens em [images]. */
    constructor(file: Path, images: ExamImageStore) : this(JsonListFile(file, ExamTemplate.serializer()), images)

    /** Todas as provas cadastradas, já com o formato antigo convertido. */
    fun all(): List<ExamTemplate> = synchronized(lock) { load() }

    /** Cadastra uma prova nova; falha se o título estiver vazio ou as questões tiverem algum problema. */
    fun add(title: String, questions: List<ExamQuestion>, durationMinutes: Int?): Result<ExamTemplate> = synchronized(lock) {
        runCatching {
            val template = ExamTemplate(UUID.randomUUID().toString(), cleanTitle(title), checked(questions), durationMinutes)
            save(load() + template)
            template
        }
    }

    /** Troca título, questões e horário da prova [id]; apaga as imagens que saíram da prova e que ninguém mais usa. */
    fun update(id: String, title: String, questions: List<ExamQuestion>, durationMinutes: Int?): Result<Unit> = synchronized(lock) {
        runCatching {
            val clean = cleanTitle(title)
            val newQuestions = checked(questions)
            val current = load()
            val old = current.firstOrNull { it.id == id }
            // As imagens em uso saem da lista que acabou de ser gravada: reler o disco poderia voltar vazio e apagar imagens em uso.
            val updated = current.map { if (it.id == id) it.copy(title = clean, questions = newQuestions, durationMinutes = durationMinutes) else it }
            save(updated)
            if (old != null) removeUnusedImages(old.imageIds(), updated)
        }
    }

    /** Copia a prova [id] com id novo e cópias das imagens; imagem que sumiu do disco não impede: a cópia fica sem ela. */
    fun duplicate(id: String): Result<ExamTemplate> = synchronized(lock) {
        runCatching {
            val current = load()
            val original = current.firstOrNull { it.id == id } ?: error("Prova cadastrada não encontrada.")
            val copied = mutableListOf<String>()
            val questions = try {
                original.questions.map { question ->
                    val imageId = question.imageId?.takeIf { images.read(it) != null }
                        ?.let { images.copy(it).getOrThrow().also(copied::add) }
                    when (question) {
                        is ExamQuestion.Essay -> question.copy(imageId = imageId)
                        is ExamQuestion.Practical -> question.copy(imageId = imageId)
                    }
                }
            } catch (e: Exception) {
                copied.forEach(images::remove)
                throw e
            }
            val copy = original.copy(id = UUID.randomUUID().toString(), title = "${original.title} (cópia)", questions = questions)
            try {
                save(current + copy)
            } catch (e: Exception) {
                copied.forEach(images::remove)
                throw e
            }
            copy
        }
    }

    /** Remove a prova [id] e as imagens que nenhuma outra prova usa. */
    fun remove(id: String): Result<Unit> = synchronized(lock) {
        runCatching {
            val current = load()
            val removed = current.firstOrNull { it.id == id }
            val rest = current.filter { it.id != id }
            save(rest)
            if (removed != null) removeUnusedImages(removed.imageIds(), rest)
        }
    }

    private fun ExamTemplate.imageIds(): Set<String> = questions.mapNotNull { it.imageId }.toSet()

    private fun removeUnusedImages(candidates: Set<String>, templates: List<ExamTemplate>) {
        val inUse = templates.flatMap { it.imageIds() }.toSet()
        (candidates - inUse).forEach(images::remove)
    }

    private fun cleanTitle(title: String): String {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "O título da prova não pode ficar vazio." }
        return clean
    }

    /** Recusa questões com problema e limpa os caminhos dos projetos. */
    private fun checked(questions: List<ExamQuestion>): List<ExamQuestion> {
        ExamQuestionRules.problems(questions).firstOrNull()?.let { error(it.message) }
        return questions.map { question ->
            val project = AssignmentRules.sanitize(Assignment("", question.project)).files
            when (question) {
                is ExamQuestion.Essay -> question.copy(project = project)
                is ExamQuestion.Practical -> question.copy(project = project)
            }
        }
    }

    private fun load(): List<ExamTemplate> = storage.read().map(::convertLegacy)

    private fun convertLegacy(template: ExamTemplate): ExamTemplate {
        val legacy = template.legacyFiles
        return if (legacy != null && template.questions.isEmpty()) {
            template.copy(
                questions = listOf(ExamQuestion.Practical(statement = "(enunciado na pasta do projeto)", project = legacy)),
                legacyFiles = null,
            )
        } else {
            template.copy(legacyFiles = null)
        }
    }

    private fun save(templates: List<ExamTemplate>) = storage.write(templates.map { it.copy(legacyFiles = null) })
}
