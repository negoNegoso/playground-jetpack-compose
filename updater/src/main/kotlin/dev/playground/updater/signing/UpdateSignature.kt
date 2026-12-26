package dev.playground.updater.signing

import dev.playground.updater.ManifestFile
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Assinatura Ed25519 de cada instalador do `atualizacao.json`.
 *
 * O SHA-256 do manifesto só prova que o arquivo chegou inteiro: quem serve o manifesto escolhe o hash. Na rede
 * da aula qualquer máquina pode se apresentar como professor, então o app só aceita um instalador cuja entrada
 * ([ManifestFile.signature]) foi assinada pela chave privada que fica no GitHub (segredo `UPDATE_SIGNING_KEY`).
 * O professor repassa as entradas sem mudar nada, por isso cada arquivo tem a sua assinatura.
 *
 * @param publicKeyBase64 chave pública Ed25519 crua (32 bytes) em base64.
 */
class UpdateSignature(publicKeyBase64: String) {
    private val publicKey: PublicKey? = runCatching { decodePublicKey(publicKeyBase64) }.getOrNull()

    /** Se a chave pública é válida. Sem ela, nenhuma atualização é aceita. */
    val isConfigured: Boolean get() = publicKey != null

    /** Se [file], o instalador [name] da versão [version], foi assinado pela chave oficial. */
    fun verify(version: String, name: String, file: ManifestFile): Boolean {
        val key = publicKey ?: return false
        val signature = file.signature ?: return false
        return runCatching {
            Signature.getInstance(ALGORITHM).run {
                initVerify(key)
                update(message(version, name, file))
                verify(Base64.getDecoder().decode(signature))
            }
        }.getOrDefault(false)
    }

    /** Chave pública e privada cruas (32 bytes cada) em base64. */
    data class KeyPair(val publicKey: String, val privateKey: String)

    companion object {
        /**
         * Chave pública oficial (par da `UPDATE_SIGNING_KEY` do GitHub). Gerada com
         * `./gradlew :updater:gerarChaveDeAssinatura`; ver docs/seguranca.md.
         */
        const val OFFICIAL_PUBLIC_KEY = "9kwjJ21aBKaif7xhT5MPpJD1C9Z07ss8EU4dWiiv7eM="

        /** A verificação usada pelos apps instalados (lazy: depende dos prefixos DER declarados abaixo). */
        val Official: UpdateSignature by lazy { UpdateSignature(OFFICIAL_PUBLIC_KEY) }

        private const val ALGORITHM = "Ed25519"
        private const val CONTEXT = "compose-playground-update/1"

        // Cabeçalhos DER fixos do Ed25519 (RFC 8410): a chave crua vem logo depois.
        private val X509_PREFIX = hex("302a300506032b6570032100")
        private val PKCS8_PREFIX = hex("302e020100300506032b657004220420")
        private const val RAW_KEY_BYTES = 32

        /**
         * Texto assinado: contexto, versão, nome, hash e tamanho, um por linha. Mudar qualquer um (ex.: oferecer
         * um instalador antigo como versão nova) invalida a assinatura. O script do CI monta o mesmo texto.
         */
        fun message(version: String, name: String, file: ManifestFile): ByteArray =
            listOf(CONTEXT, version, name, file.sha256.lowercase(), file.size.toString()).joinToString("\n").toByteArray()

        /** Assina a entrada [file] com a chave privada crua [privateKeyBase64] (usado nos testes e por ferramentas). */
        fun sign(privateKeyBase64: String, version: String, name: String, file: ManifestFile): String =
            Signature.getInstance(ALGORITHM).run {
                initSign(decodePrivateKey(privateKeyBase64))
                update(message(version, name, file))
                Base64.getEncoder().encodeToString(sign())
            }

        /** Gera um par novo. A chave privada vai só para o segredo do GitHub; a pública, para [OFFICIAL_PUBLIC_KEY]. */
        fun generateKeyPair(): KeyPair {
            val pair = KeyPairGenerator.getInstance(ALGORITHM).generateKeyPair()
            val encoder = Base64.getEncoder()
            return KeyPair(
                publicKey = encoder.encodeToString(pair.public.encoded.takeLast(RAW_KEY_BYTES).toByteArray()),
                privateKey = encoder.encodeToString(pair.private.encoded.takeLast(RAW_KEY_BYTES).toByteArray()),
            )
        }

        private fun decodePublicKey(base64: String): PublicKey {
            val raw = Base64.getDecoder().decode(base64)
            require(raw.size == RAW_KEY_BYTES) { "Chave pública Ed25519 precisa de 32 bytes" }
            return KeyFactory.getInstance(ALGORITHM).generatePublic(X509EncodedKeySpec(X509_PREFIX + raw))
        }

        private fun decodePrivateKey(base64: String): PrivateKey {
            val raw = Base64.getDecoder().decode(base64.trim())
            require(raw.size == RAW_KEY_BYTES) { "Chave privada Ed25519 precisa de 32 bytes" }
            return KeyFactory.getInstance(ALGORITHM).generatePrivate(PKCS8EncodedKeySpec(PKCS8_PREFIX + raw))
        }

        private fun hex(text: String): ByteArray = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
