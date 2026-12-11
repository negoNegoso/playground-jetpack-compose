package dev.playground.classroom.discovery

/** Estratégia para achar professores na rede (trocável nos testes). */
fun interface TeacherDiscovery {
    suspend fun discover(): List<TeacherEndpoint>
}
