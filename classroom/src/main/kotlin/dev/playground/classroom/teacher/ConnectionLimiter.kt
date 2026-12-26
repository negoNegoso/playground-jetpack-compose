package dev.playground.classroom.teacher

/**
 * Limita as conexões abertas ao mesmo tempo no professor: no total e por endereço.
 *
 * Cada conexão prende threads do pool de I/O (que cresce sem teto). Sem limite, uma máquina da rede abrindo
 * conexões sem parar faria o app do professor esgotar a memória no meio da prova. O limite por endereço
 * cabe com folga a turma simulada (`simularTurma`, todos do mesmo computador) e as conexões antigas que
 * ainda não expiraram.
 */
class ConnectionLimiter(
    private val maxTotal: Int = MAX_TOTAL,
    private val maxPerAddress: Int = MAX_PER_ADDRESS,
) {
    private val perAddress = mutableMapOf<String, Int>()
    private var total = 0

    /** Reserva uma vaga para [address]. Falso se passou de um dos limites: a conexão deve ser fechada. */
    @Synchronized
    fun tryAcquire(address: String): Boolean {
        val current = perAddress[address] ?: 0
        if (total >= maxTotal || current >= maxPerAddress) return false
        perAddress[address] = current + 1
        total++
        return true
    }

    /** Devolve a vaga de [address] quando a conexão fecha. */
    @Synchronized
    fun release(address: String) {
        val current = perAddress[address] ?: return
        if (current <= 1) perAddress.remove(address) else perAddress[address] = current - 1
        total--
    }

    companion object {
        /** Muito acima de uma turma (40 alunos), mas com teto. */
        const val MAX_TOTAL = 400

        /** Acima da turma simulada de um computador só (ver docs/desempenho.md). */
        const val MAX_PER_ADDRESS = 80
    }
}
