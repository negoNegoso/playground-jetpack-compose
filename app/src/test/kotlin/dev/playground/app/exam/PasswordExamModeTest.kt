package dev.playground.app.exam

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordExamModeTest {

    private val stateFile = Files.createTempDirectory("exam").resolve("config/modo-prova")

    @Test
    fun `desligar exige a senha e o estado sobrevive a reinicio`() {
        val hash = PasswordExamMode.hash("segredo")
        val examMode = PasswordExamMode(stateFile, hash)

        examMode.enable()
        assertTrue(PasswordExamMode(stateFile, hash).isEnabled.value, "reabrir o app mantém o modo prova")

        assertFalse(examMode.disable("chute"))
        assertTrue(examMode.isEnabled.value)

        assertTrue(examMode.disable("segredo"))
        assertFalse(PasswordExamMode(stateFile, hash).isEnabled.value)
    }

    @Test
    fun `hash igual ao gerado pelo gradle`() {
        // Valor gerado por: ./gradlew :app:processResources -PteacherPassword=abc
        kotlin.test.assertEquals(
            "b39842234e0d1eab6d1344a7de2894cf2290029afe30784161c12f67ea69951c",
            PasswordExamMode.hash("abc"),
        )
    }

    @Test
    fun `sem senha configurada desliga sem pedir senha`() {
        val examMode = PasswordExamMode(stateFile, passwordHash = null)
        examMode.enable()

        assertFalse(examMode.requiresPasswordToDisable)
        assertTrue(examMode.disable(""))
    }
}
