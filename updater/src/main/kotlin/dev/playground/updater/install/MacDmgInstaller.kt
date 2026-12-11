package dev.playground.updater.install

import java.nio.file.Files
import java.nio.file.Path

/**
 * macOS: troca o .app pelo que vem no .dmg e reabre. Se a pasta do app não
 * permite escrita (laboratório travado), vira instalação manual.
 */
class MacDmgInstaller(
    private val appPath: Path,
    private val pid: Long,
    private val runner: ProcessRunner,
) : Installer {
    /** .../Nome.app/Contents/MacOS/Nome -> .../Nome.app */
    private val bundle: Path? = generateSequence(appPath) { it.parent }.firstOrNull { it.fileName?.toString()?.endsWith(".app") == true }

    override fun plan(installer: Path): InstallPlan {
        val target = bundle ?: return ManualInstaller.plan(installer)
        if (!Files.isWritable(target.parent) || !Files.isWritable(target)) return ManualInstaller.plan(installer)
        val script = installer.resolveSibling("atualizar.sh")
        Files.writeString(script, script(installer, target))
        return InstallPlan.Automatic { runner.start(listOf("/bin/sh", script.toString())) }
    }

    internal fun script(installer: Path, target: Path): String = """
        #!/bin/sh
        while kill -0 $pid 2>/dev/null; do sleep 1; done
        MNT=${'$'}(mktemp -d)
        hdiutil attach -nobrowse -quiet -mountpoint "${'$'}MNT" "$installer" || exit 1
        APP=${'$'}(find "${'$'}MNT" -maxdepth 1 -name "*.app" | head -n 1)
        if [ -n "${'$'}APP" ]; then
          rm -rf "$target.antigo"
          if mv "$target" "$target.antigo" && ditto "${'$'}APP" "$target"; then
            rm -rf "$target.antigo"
          else
            rm -rf "$target"; mv "$target.antigo" "$target"
          fi
        fi
        hdiutil detach -quiet "${'$'}MNT"
        xattr -dr com.apple.quarantine "$target" 2>/dev/null
        open "$target"
    """.trimIndent() + "\n"
}
