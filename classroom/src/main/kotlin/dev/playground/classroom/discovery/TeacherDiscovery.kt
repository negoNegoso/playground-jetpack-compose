package dev.playground.classroom.discovery

/** Estratégia para achar professores na rede (trocável nos testes). */
fun interface TeacherDiscovery {
    /** Professores que responderam nesta busca; lista vazia se ninguém respondeu. */
    suspend fun discover(): List<TeacherEndpoint>
}
