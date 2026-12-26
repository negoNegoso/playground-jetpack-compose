package dev.playground.updater.signing

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.system.exitProcess

/**
 * Gera o par de chaves das atualizações (`./gradlew :updater:gerarChaveDeAssinatura -Psaida=<arquivo>`).
 * Grava a chave privada em `args[0]` (só o dono lê) e mostra a pública, que vai para
 * [UpdateSignature.OFFICIAL_PUBLIC_KEY]. Não sobrescreve um arquivo que já existe.
 */
fun main(args: Array<String>) {
    val output = Path.of(args.firstOrNull() ?: "chave-atualizacao.txt").toAbsolutePath()
    if (Files.exists(output)) {
        System.err.println("Já existe $output: apague-o antes se quiser mesmo trocar a chave.")
        exitProcess(1)
    }
    val keys = UpdateSignature.generateKeyPair()
    Files.writeString(output, keys.privateKey)
    runCatching { Files.setPosixFilePermissions(output, PosixFilePermissions.fromString("rw-------")) }
    println("Chave privada gravada em $output (vai para o segredo UPDATE_SIGNING_KEY e depois pode ser apagada).")
    println("CHAVE_PUBLICA=${keys.publicKey}")
}
