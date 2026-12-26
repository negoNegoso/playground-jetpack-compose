package dev.playground.teacher

import dev.playground.teacher.update.LibraryState
import dev.playground.teacher.update.StudentUpdateLibrary
import dev.playground.teacher.update.UpdateFileServer
import dev.playground.updater.AppId
import dev.playground.updater.AppVersion
import dev.playground.updater.ManifestFile
import dev.playground.updater.Platform
import dev.playground.updater.Sha256
import dev.playground.updater.UpdateManager
import dev.playground.updater.UpdateManifest
import dev.playground.updater.UpdateState
import dev.playground.updater.install.InstallPlan
import dev.playground.updater.signing.UpdateSignature
import dev.playground.updater.source.UpdateSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Professor importa a release de uma pasta e um playground antigo se atualiza por ele. */
class StudentUpdateDistributionTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val release: Path = Files.createTempDirectory("release")
    private val keys = UpdateSignature.generateKeyPair()
    private val trust = UpdateSignature(keys.publicKey)
    private val library = StudentUpdateLibrary(Files.createTempDirectory("biblioteca"), signature = trust)
    private val msi = "msi do aluno 1.2.0".toByteArray()

    @AfterTest
    fun tearDown() = scope.cancel()

    private fun writeRelease(hash: String = Sha256.of(msi.inputStream()), signWith: String? = keys.privateKey) {
        val name = Platform.Windows.installerName(AppId.Student)
        Files.write(release.resolve(name), msi)
        Files.write(release.resolve("PlaygroundProfessor-windows.msi"), "professor".toByteArray())
        val entry = ManifestFile(hash, msi.size.toLong())
        val manifest = UpdateManifest(
            "1.2.0",
            mapOf(
                name to entry.copy(signature = signWith?.let { UpdateSignature.sign(it, "1.2.0", name, entry) }),
                "PlaygroundProfessor-windows.msi" to ManifestFile(Sha256.of("professor".byteInputStream()), 9),
            ),
        )
        Files.writeString(release.resolve(UpdateManifest.FILE_NAME), manifest.encode())
    }

    @Test
    fun `importa so os instaladores do aluno com hash conferido`() = runBlocking {
        writeRelease()
        library.importFolder(release)
        val ready = assertIs<LibraryState.Ready>(library.state.value)
        assertEquals(AppVersion(1, 2, 0), ready.version)
        assertEquals(listOf("windows"), ready.platforms)
        assertEquals(setOf("ComposePlayground-windows.msi"), library.manifest()!!.files.keys)
    }

    @Test
    fun `pasta com instalador alterado e recusada`() = runBlocking {
        writeRelease(hash = "0".repeat(64))
        library.importFolder(release)
        assertIs<LibraryState.Failed>(library.state.value)
        assertEquals(null, library.manifest())
    }

    @Test
    fun `pasta sem assinatura oficial e recusada`() = runBlocking {
        writeRelease(signWith = UpdateSignature.generateKeyPair().privateKey)
        library.importFolder(release)
        assertIs<LibraryState.Failed>(library.state.value)
        assertEquals(null, library.manifest())
    }

    @Test
    fun `playground antigo baixa a versao nova pelo professor`(): Unit = runBlocking {
        writeRelease()
        library.importFolder(release)
        UpdateFileServer(library, port = 0).use { server ->
            val student = UpdateManager(
                AppId.Student, Platform.Windows, AppVersion(1, 0, 9),
                Files.createTempDirectory("aluno"), { InstallPlan.Automatic {} }, scope, signature = trust,
            )
            student.check(UpdateSource.teacher("127.0.0.1", server.port))
            val ready = assertIs<UpdateState.Ready>(student.state.value)
            assertTrue(Files.readAllBytes(ready.file).contentEquals(msi))

            // Só arquivos do manifesto: nada de sair da pasta.
            val http = HttpClient.newHttpClient()
            listOf("../atual/atualizacao.json", "PlaygroundProfessor-windows.msi", "%2e%2e/x").forEach { name ->
                val response = http.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:${server.port}/atualizacao/$name")).build(),
                    HttpResponse.BodyHandlers.discarding(),
                )
                assertEquals(404, response.statusCode(), name)
            }
        }
    }
}
