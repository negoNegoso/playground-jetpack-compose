package dev.playground.updater

import dev.playground.updater.install.InstallPlan
import dev.playground.updater.install.Installer
import dev.playground.updater.install.MacDmgInstaller
import dev.playground.updater.install.ManualInstaller
import dev.playground.updater.install.ProcessRunner
import dev.playground.updater.install.WindowsMsiInstaller
import dev.playground.updater.source.UpdateSource
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Peças puras do updater: hash, manifesto, plataforma, escolha do instalador e aviso. */
class UpdaterUnitsTest {

    @Test
    fun `sha256 bate com o vetor conhecido`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.of("abc".byteInputStream()),
        )
    }

    @Test
    fun `sha256 de arquivo e igual ao do conteudo`() {
        val file = Files.createTempFile("sha", ".bin").apply { Files.writeString(this, "instalador") }
        assertEquals(Sha256.of("instalador".byteInputStream()), Sha256.of(file))
    }

    @Test
    fun `manifesto vai e volta pelo json e acha o instalador da plataforma`() {
        val name = Platform.Linux.installerName(AppId.Student)
        val manifest = UpdateManifest("1.3.0", mapOf(name to ManifestFile("abc", 10)))
        val decoded = UpdateManifest.decode(manifest.encode())
        assertEquals(manifest, decoded)
        assertEquals(AppVersion(1, 3, 0), decoded.appVersion)
        assertEquals(name to ManifestFile("abc", 10), decoded.fileFor(AppId.Student, Platform.Linux))
        assertNull(decoded.fileFor(AppId.Teacher, Platform.Linux))
    }

    @Test
    fun `manifesto ignora campos novos e versao invalida vira nula`() {
        val decoded = UpdateManifest.decode("""{"version":"dev","files":{},"notas":"campo de uma versão futura"}""")
        assertNull(decoded.appVersion)
    }

    @Test
    fun `plataforma desconhecida e busca por id`() {
        assertEquals(Platform.Linux, Platform.current("Linux", "amd64"))
        assertNull(Platform.current("FreeBSD", "amd64"))
        assertEquals(Platform.MacIntel, Platform.fromId("macos-intel"))
        assertNull(Platform.fromId("android"))
    }

    @Test
    fun `instalador escolhido por sistema`() {
        val app = Path.of("/apps/ComposePlayground")
        val noop = ProcessRunner { }
        assertIs<WindowsMsiInstaller>(Installer.forPlatform(Platform.Windows, app, 1, noop))
        assertIs<MacDmgInstaller>(Installer.forPlatform(Platform.MacAppleSilicon, app, 1, noop))
        assertIs<MacDmgInstaller>(Installer.forPlatform(Platform.MacIntel, app, 1, noop))
        val linux = Installer.forPlatform(Platform.Linux, app, 1, noop).plan(Path.of("/tmp/x.deb"))
        assertIs<InstallPlan.Manual>(linux)
        val fromGradle = Installer.forPlatform(Platform.Windows, appPath = null, pid = 1, runner = noop).plan(Path.of("/tmp/x.msi"))
        assertIs<InstallPlan.Manual>(fromGradle)
    }

    @Test
    fun `instalacao manual explica o que fazer`() {
        val deb = ManualInstaller.plan(Path.of("/tmp/ComposePlayground-linux.deb"))
        assertIs<InstallPlan.Manual>(deb)
        assertTrue(deb.instructions.startsWith("Instale com: sudo apt install"))
        val other = ManualInstaller.plan(Path.of("/tmp/ComposePlayground-windows.msi"))
        assertIs<InstallPlan.Manual>(other)
        assertTrue(other.instructions.startsWith("Abra o arquivo para instalar"))
    }

    @Test
    fun `windows grava o script ao lado do msi e roda minimizado`() {
        val dir = Files.createTempDirectory("msi")
        val msi = dir.resolve("ComposePlayground-windows.msi")
        val started = mutableListOf<List<String>>()
        val plan = WindowsMsiInstaller(Path.of("C:/Apps/ComposePlayground.exe"), 42) { started += it }.plan(msi)
        val script = dir.resolve("atualizar.cmd")
        assertTrue(Files.exists(script))
        assertTrue(Files.readString(script).contains("\r\n"), "script do Windows usa CRLF")
        assertIs<InstallPlan.Automatic>(plan).launch()
        assertEquals(listOf("cmd.exe", "/c", "start", "\"\"", "/min", script.toString()), started.single())
    }

    @Test
    fun `aviso de atualizacao para cada estado`() {
        val version = AppVersion(1, 3, 0)
        assertNull(UpdateNotice.from(UpdateState.Idle))
        assertEquals("Baixando versão 1.3.0 (42%)", UpdateNotice.from(UpdateState.Downloading(version, "internet", 0.42f))?.text)
        val ready = UpdateNotice.from(UpdateState.Ready(version, Path.of("x.msi")))
        assertEquals(UpdateNotice("Versão 1.3.0 pronta", actionLabel = "Atualizar e reiniciar"), ready)
        val manual = UpdateNotice.from(UpdateState.Manual(version, "sudo apt install x.deb"))
        assertEquals(UpdateNotice("Versão 1.3.0 disponível", details = "sudo apt install x.deb"), manual)
    }

    @Test
    fun `fontes de atualizacao montam os enderecos`() {
        val teacher = UpdateSource.teacher("192.168.0.10", 47812)
        assertEquals("http://192.168.0.10:47812/atualizacao/atualizacao.json", teacher.manifestUri.toString())
        val internet = UpdateSource.internet("https://exemplo.dev/download/")
        assertEquals("https://exemplo.dev/download/a.msi", internet.fileUri("a.msi").toString())
        assertTrue(UpdateSource.internet().baseUrl.endsWith("/releases/latest/download"))
    }
}
