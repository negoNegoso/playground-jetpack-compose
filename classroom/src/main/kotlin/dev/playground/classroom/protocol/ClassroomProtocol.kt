package dev.playground.classroom.protocol

import kotlinx.serialization.json.Json

/** Constantes compartilhadas entre o app do professor e o playground do aluno. */
object ClassroomProtocol {
    const val SERVICE = "compose-playground-classroom"

    /**
     * Sobe quando uma mudança quebra a compatibilidade entre versões dos apps. O professor recusa o aluno
     * com versão diferente e pede para atualizar. 6: a prova leva questões e as imagens vão em mensagens próprias.
     * 7: o mesmo aluno pode estar em várias provas abertas ao mesmo tempo (vários `ExamStarted` convivem).
     */
    const val VERSION = 7

    /** Maior foto (PNG) aceita: em base64 cabe na linha de [MAX_MESSAGE_CHARS] com folga. */
    const val MAX_FRAME_BYTES = 512 * 1024

    /** Porta UDP em que o professor escuta as perguntas de descoberta. */
    const val DISCOVERY_PORT = 47810

    /** Porta TCP das conexões dos alunos. */
    const val TCP_PORT = 47811

    const val KEEP_ALIVE_MILLIS = 5_000L

    /** Sem nenhuma mensagem por esse tempo, a conexão é considerada perdida. */
    const val READ_TIMEOUT_MILLIS = 15_000

    /** Limite de uma mensagem, para um cliente malformado não esgotar a memória. */
    const val MAX_MESSAGE_CHARS = 1_000_000

    /** Texto total de uma entrega de prova. Com aspas escapadas no JSON (o pior caso, o dobro) ainda cabe em [MAX_MESSAGE_CHARS]. */
    const val EXAM_MAX_TOTAL_CHARS = 400_000

    val json: Json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}
