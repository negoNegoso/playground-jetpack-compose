package dev.playground.app.workspace

import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.io.path.writeText

/** Guarda o workspace numa pasta do computador do aluno (ex.: ~/ComposePlayground). */
@OptIn(kotlin.io.path.ExperimentalPathApi::class) // deleteRecursively
class FileSystemWorkspaceRepository(private val root: Path) : WorkspaceRepository {

    /**
     * Lista o workspace sem desistir por causa de uma subpasta: o que não dá para
     * ler fica de fora (pasta sem permissão continua listada, para o nome seguir
     * ocupado). Só lança erro se nem a raiz puder ser usada.
     */
    override fun load(): WorkspaceSnapshot {
        root.createDirectories()
        // Atalho (link simbólico) para a pasta: percorre a pasta de verdade.
        val base = runCatching { root.toRealPath() }.getOrDefault(root)
        val files = mutableMapOf<String, String>()
        val folders = mutableSetOf<String>()
        Files.walkFileTree(base, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (dir == base) return FileVisitResult.CONTINUE
                if (isHidden(base, dir)) return FileVisitResult.SKIP_SUBTREE
                folders += relative(base, dir)
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isRegularFile && WorkspacePaths.isWorkspaceFile(file.toString()) && !isHidden(base, file)) {
                    readOrNull(file)?.let { files[relative(base, file)] = it }
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult {
                if (file != base && !isHidden(base, file)) folders += relative(base, file) // pasta sem permissão: nome ocupado
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult = FileVisitResult.CONTINUE
        })
        return WorkspaceSnapshot(files, folders)
    }

    /**
     * Grava num temporário oculto ao lado e troca de uma vez: o app encerrado no meio da gravação deixa o
     * arquivo antigo inteiro, nunca pela metade. O temporário é oculto, então não aparece na árvore se sobrar.
     */
    override fun writeFile(path: String, content: String) {
        val target = resolve(path).also { it.parent.createDirectories() }
        // Nome curto e oculto, qualquer que seja o tamanho do nome do arquivo do aluno.
        val temp = Files.createTempFile(target.parent, ".salvando-", ".tmp")
        try {
            // Se nem o temporário pôde ser gravado (disco cheio), o erro sobe e o arquivo do aluno fica intacto.
            temp.writeText(content)
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: IOException) {
                // Troca recusada (sistema sem troca atômica, antivírus segurando o arquivo no Windows): grava direto.
                target.writeText(content)
            }
        } finally {
            runCatching { temp.deleteIfExists() }
        }
    }

    override fun createFile(path: String, content: String) {
        val target = resolve(path).also { it.parent.createDirectories() }
        Files.writeString(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
    }

    override fun createFolder(path: String) {
        resolve(path).createDirectories()
    }

    override fun rename(from: String, to: String) {
        val source = resolve(from)
        val target = resolve(to)
        target.parent.createDirectories()
        if (target.exists() && runCatching { Files.isSameFile(source, target) }.getOrDefault(false)) {
            // Só maiúsculas no Mac/Windows: origem e destino são "o mesmo arquivo" e o move não faz nada.
            val temporary = source.resolveSibling(source.fileName.toString() + ".renomeando")
            source.moveTo(temporary)
            try {
                temporary.moveTo(target)
            } catch (e: IOException) {
                temporary.moveTo(source) // devolve o nome original: nada some
                throw e
            }
        } else {
            source.moveTo(target)
        }
    }

    override fun delete(path: String) {
        val target = resolve(path)
        if (target.exists()) target.deleteRecursively()
    }

    /**
     * Um arquivo sem permissão ou enorme (ex.: um CSV de dados que o aluno largou
     * na pasta) fica de fora em vez de impedir o playground de abrir.
     */
    private fun readOrNull(file: Path): String? = runCatching {
        if (Files.size(file) > MAX_FILE_BYTES) null else file.readText()
    }.getOrNull()

    private companion object {
        const val MAX_FILE_BYTES = 1_000_000L
    }

    private fun relative(base: Path, path: Path): String = path.relativeTo(base).joinToString(WorkspacePaths.SEPARATOR)

    private fun isHidden(base: Path, path: Path): Boolean =
        path.relativeTo(base).any { it.toString().startsWith(".") } || runCatching { Files.isHidden(path) }.getOrDefault(false)

    /** Impede que um caminho escape da pasta do workspace. */
    private fun resolve(path: String): Path {
        val resolved = root.resolve(path.replace(WorkspacePaths.SEPARATOR, root.fileSystem.separator)).normalize()
        require(resolved.startsWith(root) && resolved != root) { "Caminho fora do workspace: $path" }
        return resolved
    }
}
