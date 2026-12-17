package dev.playground.app.classroom

/**
 * Qual prova o aluno está vendo, quando há várias ao mesmo tempo (v3.0.0). Imutável: cada mudança devolve outra.
 * A primeira prova é escolhida sozinha; prova nova não rouba a escolha e fica "nova" ([seen]) até o aluno abrir.
 */
internal data class ExamSelection(
    /** Prova mostrada na faixa e no painel; nula sem prova. */
    val selectedId: String? = null,
    /** Provas que o aluno já viu (abriu ou que foram escolhidas sozinhas). */
    val seen: Set<String> = emptySet(),
) {
    /**
     * Acompanha a lista de provas [ids] (ordem de chegada): a escolhida que saiu da lista dá lugar à primeira
     * restante, que conta como vista. Sem prova, nada fica escolhido.
     */
    fun reconcile(ids: List<String>): ExamSelection {
        val selected = selectedId?.takeIf { it in ids } ?: ids.firstOrNull()
        return ExamSelection(selected, (seen + listOfNotNull(selected)).filterTo(mutableSetOf()) { it in ids })
    }

    /** O aluno abriu a prova [id]. Ignorado se ela não está em [ids]. */
    fun select(id: String, ids: List<String>): ExamSelection = if (id in ids) ExamSelection(id, seen + id) else this

    /** A prova [id] chegou e o aluno ainda não abriu. */
    fun isNew(id: String): Boolean = id !in seen
}
