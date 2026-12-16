package dev.playground.classroom.protocol

/** Problema que impede o cadastro da prova; [message] é o texto exato mostrado na interface. */
sealed interface QuestionProblem {
    /** Texto para a interface, em português. */
    val message: String

    /** Enunciado da questão [index] (começa em 0) está vazio. */
    data class EmptyStatement(val index: Int) : QuestionProblem {
        override val message get() = "O enunciado da questão ${index + 1} não pode ficar vazio."
    }

    /** Enunciado da questão [index] (começa em 0) passou do limite. */
    data class StatementTooLong(val index: Int) : QuestionProblem {
        override val message get() =
            "O enunciado da questão ${index + 1} passou do limite de ${ExamQuestionRules.MAX_STATEMENT_CHARS} caracteres."
    }

    /** O projeto da questão prática [index] (começa em 0) não tem arquivo .kt. */
    data class PracticalWithoutKotlin(val index: Int) : QuestionProblem {
        override val message get() = "O projeto da questão ${index + 1} não tem nenhum arquivo .kt."
    }

    /** Nenhuma dissertativa. */
    data object MissingEssay : QuestionProblem {
        override val message get() = "Falta pelo menos uma questão dissertativa."
    }

    /** Nenhuma prática. */
    data object MissingPractical : QuestionProblem {
        override val message get() = "Falta pelo menos uma questão prática."
    }

    /** Dissertativas demais. */
    data object TooManyEssays : QuestionProblem {
        override val message get() = "Use no máximo ${ExamQuestionRules.MAX_PER_KIND} questões dissertativas."
    }

    /** Práticas demais. */
    data object TooManyPracticals : QuestionProblem {
        override val message get() = "Use no máximo ${ExamQuestionRules.MAX_PER_KIND} questões práticas."
    }

    /** A entrega do aluno teria [files] arquivos, acima de [AssignmentRules.MAX_FILES]. */
    data class TooManyDeliveryFiles(val files: Int) : QuestionProblem {
        override val message get() =
            "A entrega teria $files arquivos; o limite é ${AssignmentRules.MAX_FILES} (respostas e projetos somados)."
    }

    /** Enunciados e projetos somam [chars] caracteres, acima do limite da prova. */
    data class TooLarge(val chars: Int) : QuestionProblem {
        override val message get() =
            "A prova passou do limite de ${ExamQuestionRules.MAX_EXAM_CHARS / 1000} mil caracteres (${chars / 1000} mil)."
    }
}

/** Regras das questões de uma prova: composição, tamanhos e limpeza dos projetos. */
object ExamQuestionRules {
    /** Máximo de questões de cada tipo. */
    const val MAX_PER_KIND = 2

    /** Caracteres por enunciado. */
    const val MAX_STATEMENT_CHARS = 10_000

    /** Caracteres de enunciados e projetos da prova inteira. */
    const val MAX_EXAM_CHARS = 300_000

    /** Caracteres por resposta dissertativa. */
    const val MAX_ESSAY_ANSWER_CHARS = 20_000

    /** Tudo que impede cadastrar [questions]; vazio quando a prova é válida. */
    fun problems(questions: List<ExamQuestion>): List<QuestionProblem> {
        val result = mutableListOf<QuestionProblem>()
        questions.forEachIndexed { index, q ->
            if (q.statement.isBlank()) result += QuestionProblem.EmptyStatement(index)
            if (q.statement.length > MAX_STATEMENT_CHARS) result += QuestionProblem.StatementTooLong(index)
            if (q is ExamQuestion.Practical && q.project.isNotEmpty() && q.project.keys.none { it.endsWith(".kt", ignoreCase = true) }) {
                result += QuestionProblem.PracticalWithoutKotlin(index)
            }
        }
        val essays = questions.count { it is ExamQuestion.Essay }
        val practicals = questions.count { it is ExamQuestion.Practical }
        if (essays == 0) result += QuestionProblem.MissingEssay
        if (practicals == 0) result += QuestionProblem.MissingPractical
        if (essays > MAX_PER_KIND) result += QuestionProblem.TooManyEssays
        if (practicals > MAX_PER_KIND) result += QuestionProblem.TooManyPracticals
        val deliveryFiles = deliveryFiles(questions)
        if (deliveryFiles > AssignmentRules.MAX_FILES) result += QuestionProblem.TooManyDeliveryFiles(deliveryFiles)
        val total = totalChars(questions)
        if (total > MAX_EXAM_CHARS) result += QuestionProblem.TooLarge(total)
        return result
    }

    /** Mantém só os arquivos seguros do projeto, pelas mesmas regras dos enunciados de tarefa. */
    fun sanitizeProject(project: Map<String, String>): Map<String, String> =
        AssignmentRules.sanitize(Assignment("projeto", project)).files

    /**
     * Arquivos que a entrega do aluno leva: um `questao-N.md` por dissertativa e os arquivos do projeto de cada
     * prática; a prática sem projeto ganha um `Main.kt`, então conta 1.
     */
    fun deliveryFiles(questions: List<ExamQuestion>): Int = questions.sumOf { question ->
        when (question) {
            is ExamQuestion.Essay -> 1
            is ExamQuestion.Practical -> question.project.size.coerceAtLeast(1)
        }
    }

    /** Soma dos caracteres de enunciados e arquivos de projeto. */
    fun totalChars(questions: List<ExamQuestion>): Int =
        questions.sumOf { q -> q.statement.length + q.project.values.sumOf { it.length } }
}
