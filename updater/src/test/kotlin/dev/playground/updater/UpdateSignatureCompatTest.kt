package dev.playground.updater

import dev.playground.updater.signing.UpdateSignature
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * O CI assina com Python (.github/scripts/manifesto.py) e o app confere em Kotlin: os dois precisam montar o mesmo
 * texto. Entrada gerada pelo script com uma chave descartável, só de teste.
 */
class UpdateSignatureCompatTest {
    private val testKey = UpdateSignature("uYGzDqRYBGXv5h98UX4jcIQle0u4CtWOpqIpHUVbmYE=")
    private val fromScript = ManifestFile(
        sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
        size = 3,
        signature = "oZUEhUhppHhJb/byyi4QJw1siiQ4Fcpcc4dK3L9QY7P+eZJIjH1MGkwjFiSF7vldQdK6I9cORj7D+lThHmuQBg==",
    )

    @Test
    fun `assinatura feita pelo script do CI confere no app`() {
        assertTrue(testKey.verify("9.9.9", "ComposePlayground-windows.msi", fromScript))
    }

    @Test
    fun `qualquer campo trocado invalida a assinatura`() {
        assertFalse(testKey.verify("9.9.8", "ComposePlayground-windows.msi", fromScript))
        assertFalse(testKey.verify("9.9.9", "ComposePlayground-linux.deb", fromScript))
        assertFalse(testKey.verify("9.9.9", "ComposePlayground-windows.msi", fromScript.copy(size = 4)))
        assertFalse(testKey.verify("9.9.9", "ComposePlayground-windows.msi", fromScript.copy(signature = "lixo")))
    }

    @Test
    fun `a chave oficial esta configurada`() {
        assertTrue(UpdateSignature.Official.isConfigured, "Gere a chave: ver docs/seguranca.md")
    }
}
