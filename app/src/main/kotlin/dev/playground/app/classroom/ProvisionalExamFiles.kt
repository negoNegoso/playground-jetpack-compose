package dev.playground.app.classroom

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.student.ExamView

/**
 * Questões da prova achatadas em arquivos, como o app abria antes das questões: `questao-N.md` com o
 * enunciado e `questao-N/<arquivo>` para o projeto da questão N (começa em 1), passando pelas regras de
 * segurança dos enunciados. Provisório até a Task 9, que cria uma pasta por questão.
 */
internal fun provisionalExamFiles(view: ExamView): Map<String, String> {
    val flattened = buildMap {
        view.questions.forEachIndexed { index, question ->
            val n = index + 1
            put("questao-$n.md", question.statement)
            question.project.forEach { (path, content) -> put("questao-$n/$path", content) }
        }
    }
    return AssignmentRules.sanitize(Assignment(view.title, flattened)).files
}
