package dev.playground.app.classroom

/**
 * Janela deslizante: no máximo [maxEvents] em [windowMillis]. Protege o aluno de
 * um "professor" (qualquer máquina da rede) mandando enunciados sem parar.
 */
class RateLimiter(
    private val maxEvents: Int,
    private val windowMillis: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val events = ArrayDeque<Long>()

    /** Registra um evento e diz se ele cabe na janela; false quando passou de [maxEvents]. */
    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        while (events.isNotEmpty() && now - events.first() >= windowMillis) events.removeFirst()
        if (events.size >= maxEvents) return false
        events.addLast(now)
        return true
    }
}
