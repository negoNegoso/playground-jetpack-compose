package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.classroom.protocol.ImageCheck
import dev.playground.classroom.protocol.QuestionProblem
import dev.playground.classroom.teacher.ExamTemplate
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

/**
 * Um item da conferência da prova. [ok] falso marca um problema ou um aviso; nenhum deles bloqueia
 * (a prova já está salva): o professor decide se volta para editar.
 */
data class CheckItem(val ok: Boolean, val text: String)

/** Conferência "como o aluno vê": composição, imagens, projetos e tamanho de uma prova cadastrada. Sem compilar. */
object ExamCheck {
    /**
     * Itens da conferência de [template], nesta ordem: composição; imagens que abrem (e uma linha por imagem que não
     * abre); projeto de cada prática; tamanho da prova; entrega com arquivos demais (só se passar do limite); e o
     * aviso de cada questão sem imagem. [images] devolve os bytes
     * de uma imagem pelo id, ou nulo se ela não existe mais.
     */
    fun of(template: ExamTemplate, images: (String) -> ByteArray?): List<CheckItem> {
        val questions = template.questions
        return buildList {
            add(composition(questions))
            addAll(imageItems(questions, images))
            questions.forEachIndexed { index, question ->
                if (question is ExamQuestion.Practical) add(projectItem(index + 1, question.project))
            }
            add(sizeItem(questions))
            ExamQuestionRules.problems(questions).filterIsInstance<QuestionProblem.TooManyDeliveryFiles>()
                .forEach { add(CheckItem(false, it.message)) }
            questions.forEachIndexed { index, question ->
                if (question.imageId == null) add(CheckItem(false, "Questão ${index + 1} não tem imagem (ok se for de propósito)"))
            }
        }
    }

    /** Verdadeiro quando [bytes] existem, cumprem as regras da imagem e decodificam por inteiro, como no app do aluno. */
    internal fun opens(bytes: ByteArray?): Boolean {
        if (bytes == null || ExamImageRules.check(bytes) !is ImageCheck.Ok) return false
        return runCatching { ImageIO.read(ByteArrayInputStream(bytes)) != null }.getOrDefault(false)
    }

    private fun composition(questions: List<ExamQuestion>): CheckItem {
        val essays = questions.count { it is ExamQuestion.Essay }
        val practicals = questions.count { it is ExamQuestion.Practical }
        val wrong = setOf(
            QuestionProblem.MissingEssay,
            QuestionProblem.MissingPractical,
            QuestionProblem.TooManyEssays,
            QuestionProblem.TooManyPracticals,
        )
        val ok = ExamQuestionRules.problems(questions).none { it in wrong }
        val essayText = if (essays == 1) "1 dissertativa" else "$essays dissertativas"
        val practicalText = if (practicals == 1) "1 prática" else "$practicals práticas"
        return CheckItem(ok, "$essayText e $practicalText")
    }

    private fun imageItems(questions: List<ExamQuestion>, images: (String) -> ByteArray?): List<CheckItem> {
        val opened = mutableListOf<Long>()
        val failed = mutableListOf<CheckItem>()
        questions.forEachIndexed { index, question ->
            val id = question.imageId ?: return@forEachIndexed
            val bytes = images(id)
            if (bytes != null && opens(bytes)) opened += ExamImageRules.kilobytes(bytes.size.toLong())
            else failed += CheckItem(false, "A imagem da questão ${index + 1} não abre")
        }
        if (opened.isEmpty()) return failed
        val sizes = when {
            opened.size == 1 -> "${opened.single()} KB"
            opened.distinct().size == 1 -> "${opened.first()} KB cada"
            // "1 KB, 2 KB e 3 KB".
            else -> opened.dropLast(1).joinToString(", ") { "$it KB" } + " e ${opened.last()} KB"
        }
        val count = if (opened.size == 1) "1 imagem abre" else "${opened.size} imagens abrem"
        return listOf(CheckItem(true, "$count ($sizes)")) + failed
    }

    private fun projectItem(number: Int, project: Map<String, String>): CheckItem {
        if (project.isEmpty()) return CheckItem(false, "Questão $number não tem projeto (ok se for de propósito)")
        val files = if (project.size == 1) "1 arquivo" else "${project.size} arquivos"
        val hasKotlin = project.keys.any { it.endsWith(".kt", ignoreCase = true) }
        return CheckItem(hasKotlin, "Projeto da questão $number: $files, ${if (hasKotlin) "com" else "sem"} .kt")
    }

    private fun sizeItem(questions: List<ExamQuestion>): CheckItem {
        val chars = ExamQuestionRules.totalChars(questions)
        // Arredonda para cima: a prova nunca parece menor do que é.
        val thousands = (chars + THOUSAND - 1) / THOUSAND
        return CheckItem(
            chars <= ExamQuestionRules.MAX_EXAM_CHARS,
            "Tamanho: $thousands mil de ${ExamQuestionRules.MAX_EXAM_CHARS / THOUSAND} mil caracteres",
        )
    }

    private const val THOUSAND = 1000
}
