package dev.playground.updater

import com.sun.net.httpserver.HttpServer
import dev.playground.updater.install.InstallPlan
import dev.playground.updater.install.Installer
import dev.playground.updater.install.MacDmgInstaller
import dev.playground.updater.install.WindowsMsiInstaller
import dev.playground.updater.signing.UpdateSignature
import dev.playground.updater.source.UpdateSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdaterTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dir: Path = Files.createTempDirectory("updater-test")
    private val installerBytes = "instalador falso".toByteArray()
    private val files = mutableMapOf<String, ByteArray>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            val body = files[exchange.requestURI.path.removePrefix("/")]
            if (body == null) exchange.sendResponseHeaders(404, -1)
            else exchange.sendResponseHeaders(200, body.size.toLong()).also { exchange.responseBody.use { it.write(body) } }
            exchange.close()
        }
        start()
    }
    private val source = UpdateSource("teste", "http://127.0.0.1:${server.address.port}")
    private val keys = UpdateSignature.generateKeyPair()

    @AfterTest
    fun tearDown() {
        server.stop(0)
        scope.cancel()
    }

    private fun publish(
        version: String,
        content: ByteArray = installerBytes,
        hash: String = Sha256.of(content.inputStream()),
        size: Long = content.size.toLong(),
        signWith: String? = keys.privateKey,
        signedVersion: String = version,
    ) {
        val name = Platform.Windows.installerName(AppId.Student)
        val unsigned = ManifestFile(hash, size)
        val entry = unsigned.copy(signature = signWith?.let { UpdateSignature.sign(it, signedVersion, name, unsigned) })
        files[name] = content
        files[UpdateManifest.FILE_NAME] = UpdateManifest(version, mapOf(name to entry)).encode().toByteArray()
    }

    private fun manager(current: String?, installer: Installer = Installer { InstallPlan.Automatic {} }) =
        UpdateManager(AppId.Student, Platform.Windows, AppVersion.parse(current), dir, installer, scope, signature = UpdateSignature(keys.publicKey))

    @Test
    fun `versoes sao comparadas numericamente`() {
        assertTrue(AppVersion.parse("1.0.10")!! > AppVersion.parse("1.0.9")!!)
        assertTrue(AppVersion.parse("v2.0.0")!! > AppVersion.parse("1.99.99")!!)
        assertNull(AppVersion.parse("1.0"))
        assertNull(AppVersion.parse("dev"))
    }

    @Test
    fun `plataforma e nome do instalador`() {
        assertEquals(Platform.MacAppleSilicon, Platform.current("Mac OS X", "aarch64"))
        assertEquals(Platform.MacIntel, Platform.current("Mac OS X", "x86_64"))
        assertEquals(Platform.Windows, Platform.current("Windows 11", "amd64"))
        assertEquals("PlaygroundProfessor-linux.deb", Platform.Linux.installerName(AppId.Teacher))
    }

    @Test
    fun `baixa versao nova e fica pronta para instalar`() = runBlocking {
        publish("1.2.0")
        val manager = manager("1.1.0")
        manager.check(source)
        val ready = assertIs<UpdateState.Ready>(manager.state.value)
        assertEquals("1.2.0", ready.version.toString())
        assertTrue(Files.readAllBytes(ready.file).contentEquals(installerBytes))
    }

    @Test
    fun `mesma versao ou mais antiga nao baixa nada`() = runBlocking {
        publish("1.1.0")
        val manager = manager("1.1.0")
        manager.check(source)
        assertEquals(UpdateState.Idle, manager.state.value)
    }

    @Test
    fun `instalador adulterado e recusado`() = runBlocking {
        publish("1.2.0", content = "malicioso".toByteArray(), hash = Sha256.of(installerBytes.inputStream()))
        val manager = manager("1.1.0")
        manager.check(source)
        assertEquals(UpdateState.Idle, manager.state.value)
        assertTrue(Files.walk(dir).noneMatch { it.fileName.toString().endsWith(".msi") })
    }

    @Test
    fun `manifesto sem assinatura e recusado sem baixar nada`() = runBlocking {
        publish("1.2.0", signWith = null)
        val manager = manager("1.1.0")
        manager.check(source)
        assertEquals(UpdateState.Idle, manager.state.value)
        assertTrue(Files.walk(dir).noneMatch { it.fileName.toString().endsWith(".msi") })
    }

    @Test
    fun `assinatura de outra chave e recusada`() = runBlocking {
        publish("1.2.0", signWith = UpdateSignature.generateKeyPair().privateKey)
        val manager = manager("1.1.0")
        manager.check(source)
        assertEquals(UpdateState.Idle, manager.state.value)
    }

    @Test
    fun `instalador antigo assinado nao vira versao nova`() = runBlocking {
        publish("9.0.0", signedVersion = "1.0.0")
        val manager = manager("1.1.0")
        manager.check(source)
        assertEquals(UpdateState.Idle, manager.state.value)
    }

    @Test
    fun `servidor que manda mais que o tamanho do manifesto e cortado`() = runBlocking {
        publish("1.2.0", content = ByteArray(2 * 1024 * 1024), size = installerBytes.size.toLong())
        val manager = manager("1.1.0")
        manager.check(source)
        assertEquals(UpdateState.Idle, manager.state.value)
        assertTrue(Files.walk(dir).noneMatch { Files.isRegularFile(it) })
    }

    @Test
    fun `sem chave publica configurada nada e aceito`() {
        val entry = ManifestFile("ab", 1)
        val signed = entry.copy(signature = UpdateSignature.sign(keys.privateKey, "1.0.0", "a.msi", entry))
        assertTrue(UpdateSignature(keys.publicKey).verify("1.0.0", "a.msi", signed))
        assertTrue(!UpdateSignature("").isConfigured)
        assertTrue(!UpdateSignature("").verify("1.0.0", "a.msi", signed))
    }

    @Test
    fun `sem rede ou rodando pelo gradle nao quebra nada`() = runBlocking {
        manager("1.0.0").check(UpdateSource("off", "http://127.0.0.1:1"))
        val dev = manager(null)
        dev.check(source)
        assertEquals(UpdateState.Idle, dev.state.value)
    }

    @Test
    fun `linux vira instrucao manual`(): Unit = runBlocking {
        publish("1.2.0")
        val manager = manager("1.1.0") { InstallPlan.Manual(it, "sudo apt install") }
        manager.check(source)
        assertIs<UpdateState.Manual>(manager.state.value)
    }

    @Test
    fun `instalar dispara o processo e pede para fechar o app`() = runBlocking {
        publish("1.2.0")
        var launched = false
        val manager = manager("1.1.0") { InstallPlan.Automatic { launched = true } }
        manager.check(source)
        assertTrue(manager.install())
        assertTrue(launched)
    }

    @Test
    fun `scripts de instalacao esperam o app fechar e reabrem`() {
        val windows = WindowsMsiInstaller(Path.of("C:/Apps/ComposePlayground.exe"), 42, { }).script(Path.of("C:/tmp/a.msi"))
        assertTrue("PID eq 42" in windows && "msiexec /i" in windows && "ComposePlayground.exe" in windows)
        val mac = MacDmgInstaller(Path.of("/Applications/X.app/Contents/MacOS/X"), 7, { })
            .script(Path.of("/tmp/x.dmg"), Path.of("/Applications/X.app"))
        assertTrue("kill -0 7" in mac && "hdiutil attach" in mac && "open \"/Applications/X.app\"" in mac)
    }
}
