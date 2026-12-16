package dev.playground.classroom.protocol

import kotlinx.serialization.builtins.serializer

/**
 * Entrega medida antes de sair do aluno.
 *
 * @property files o que vai para o professor; sempre cabe no que ele aceita.
 * @property oversized números das questões (começam em 1) que não couberam inteiras, em ordem; vazio quando tudo coube.
 */
data class DeliveryFit(val files: Map<String, String>, val oversized: List<Int>)

/**
 * Limites da entrega da prova, conferidos no aluno antes de enviar. O professor corta em silêncio o que passa de
 * [AssignmentRules.MAX_FILES] arquivos e uma linha acima de [ClassroomProtocol.MAX_MESSAGE_CHARS] derruba a conexão
 * (e a entrega pendente seria reenviada para sempre, sem nunca caber). Aqui o corte é feito antes, e a questão
 * que não coube é avisada ao aluno.
 */
object ExamDeliveryRules {
    /** Folga da linha para o resto da mensagem (tipo, id da prova, horário, marca de atraso). */
    private const val LINE_MARGIN_CHARS = 10_000

    private val QUESTION_PATH = Regex("questao-(\\d+)(?:\\.md|/.+)")

    /**
     * O que de [files] (`questao-N.md` e `questao-N/<arquivo>`) cabe na entrega: respostas dissertativas primeiro
     * (são pequenas), depois os arquivos dos projetos, na ordem das questões. Arquivo que não cabe fica de fora e a
     * questão dele entra em [DeliveryFit.oversized]. Passar o resultado de novo não muda nada.
     */
    fun fit(files: Map<String, String>): DeliveryFit {
        val ordered = files.entries.sortedWith(
            compareBy({ '/' in it.key }, { questionOf(it.key) ?: Int.MAX_VALUE }, { it.key }),
        )
        val kept = sortedMapOf<String, String>()
        val oversized = sortedSetOf<Int>()
        var chars = 0
        var line = 0
        for ((path, content) in ordered) {
            val cost = encodedLength(path) + encodedLength(content) + 2 // ":" e ","
            val fits = kept.size < AssignmentRules.MAX_FILES &&
                chars + content.length <= ClassroomProtocol.EXAM_MAX_TOTAL_CHARS &&
                line + cost <= ClassroomProtocol.MAX_MESSAGE_CHARS - LINE_MARGIN_CHARS
            if (fits) {
                kept[path] = content
                chars += content.length
                line += cost
            } else {
                questionOf(path)?.let(oversized::add)
            }
        }
        return DeliveryFit(kept, oversized.toList())
    }

    /** Número da questão de um caminho da entrega, ou nulo se não é `questao-N.md` nem `questao-N/...`. */
    private fun questionOf(path: String): Int? = QUESTION_PATH.matchEntire(path)?.groupValues?.get(1)?.toIntOrNull()

    /** Tamanho do texto dentro da linha JSON, com aspas e escapes. */
    private fun encodedLength(text: String): Int = ClassroomProtocol.json.encodeToString(String.serializer(), text).length
}
