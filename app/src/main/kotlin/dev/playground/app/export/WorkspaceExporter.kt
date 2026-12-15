package dev.playground.app.export

import dev.playground.app.workspace.WorkspacePaths
import dev.playground.app.workspace.WorkspaceSnapshot
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createDirectories
import kotlin.io.path.outputStream
import kotlin.io.path.writeText

/** O que o aluno quer baixar. */
sealed interface ExportTarget {
    /** Nome sugerido para o arquivo salvo. */
    val suggestedName: String

    /** Um arquivo, salvo como está. */
    data class SingleFile(val path: String) : ExportTarget {
        override val suggestedName = WorkspacePaths.nameOf(path)
    }

    /** Uma pasta (ex.: projeto atual) compactada. */
    data class Folder(val path: String) : ExportTarget {
        override val suggestedName = "${WorkspacePaths.nameOf(path)}.zip"
    }

    /** Todos os projetos, num .zip só. */
    data object Everything : ExportTarget {
        override val suggestedName = "compose-playground.zip"
    }
}

/** Gera os arquivos de exportação a partir do estado atual (inclui o que ainda não foi gravado). */
class WorkspaceExporter {

    /** Retorna quantos arquivos foram exportados. */
    fun export(snapshot: WorkspaceSnapshot, target: ExportTarget, destination: Path): Int {
        destination.parent?.createDirectories()
        return when (target) {
            is ExportTarget.SingleFile -> {
                destination.writeText(snapshot.files.getValue(target.path))
                1
            }
            is ExportTarget.Folder -> zip(
                snapshot.files.filterKeys { WorkspacePaths.isSameOrInside(it, target.path) },
                baseFolder = WorkspacePaths.parentOf(target.path),
                destination = destination,
            )
            ExportTarget.Everything -> zip(snapshot.files, baseFolder = null, destination = destination)
        }
    }

    /** Dentro do zip, os caminhos começam na pasta exportada (ex.: "projeto/Main.kt"). */
    private fun zip(files: Map<String, String>, baseFolder: String?, destination: Path): Int {
        ZipOutputStream(destination.outputStream()).use { zip ->
            files.toSortedMap().forEach { (path, content) ->
                val name = baseFolder?.let { path.removePrefix(it + WorkspacePaths.SEPARATOR) } ?: path
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return files.size
    }
}
