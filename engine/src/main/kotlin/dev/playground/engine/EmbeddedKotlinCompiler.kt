package dev.playground.engine

import dev.playground.engine.dependencies.Library
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.common.arguments.K2JVMCompilerArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.name
import kotlin.io.path.writeText
import kotlin.time.measureTimedValue

/**
 * Compila código Kotlin + Compose dentro do próprio processo, sem internet,
 * usando o compilador Kotlin embutido e o plugin do Compose.
 */
class EmbeddedKotlinCompiler(
    private val classpathProvider: ClasspathProvider = RuntimeClasspathProvider(),
    private val workDir: Path = Files.createTempDirectory("compose-playground"),
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SourceCompiler {

    /** O compilador não é thread-safe para execuções simultâneas. */
    private val mutex = Mutex()
    private var runCounter = 0

    override suspend fun compile(sources: List<SourceFile>, libraries: Set<Library>): CompilationResult =
        withContext(dispatcher) {
            mutex.withLock {
                val (result, duration) = measureTimedValue { compileBlocking(sources, libraries) }
                result(duration.inWholeMilliseconds)
            }
        }

    private fun compileBlocking(sources: List<SourceFile>, libraries: Set<Library>): (Long) -> CompilationResult {
        val run = workDir.resolve("run-${runCounter++}")
        val srcDir = run.resolve("src").createDirectories()
        val outDir = run.resolve("classes").createDirectories()
        val files = sources.map { source ->
            srcDir.resolve(source.name).normalize().also { file ->
                require(file.startsWith(srcDir)) { "Caminho inválido: ${source.name}" }
                file.parent.createDirectories()
                file.writeText(source.content)
            }
        }

        val collector = DiagnosticCollector(srcDir)
        val arguments = K2JVMCompilerArguments().apply {
            freeArgs = files.map { it.toString() }
            destination = outDir.toString()
            classpath = classpathProvider.compileClasspath(libraries).joinToString(File.pathSeparator)
            pluginClasspaths = classpathProvider.compilerPlugins().map(Path::toString).toTypedArray()
            jdkHome = System.getProperty("java.home")
            jvmTarget = JVM_TARGET
            moduleName = "playground"
            noStdlib = true
            noReflect = true
            reportPerf = false
        }

        val exitCode = K2JVMCompiler().exec(collector, Services.EMPTY, arguments)
        return { millis ->
            if (exitCode == ExitCode.OK && !collector.hasErrors()) {
                CompilationResult.Success(outDir, collector.diagnostics, millis)
            } else {
                CompilationResult.Failure(collector.diagnostics, millis)
            }
        }
    }

    private class DiagnosticCollector(private val srcDir: Path) : MessageCollector {
        val diagnostics = mutableListOf<Diagnostic>()

        override fun clear() = diagnostics.clear()

        override fun hasErrors(): Boolean = diagnostics.any { it.severity == Severity.ERROR }

        override fun report(
            severity: CompilerMessageSeverity,
            message: String,
            location: CompilerMessageSourceLocation?,
        ) {
            val mapped = severity.toSeverity() ?: return
            diagnostics += Diagnostic(
                severity = mapped,
                message = message,
                file = location?.path?.let(::relativeName),
                line = location?.line?.takeIf { it > 0 },
                column = location?.column?.takeIf { it > 0 },
            )
        }

        /** Caminho relativo à raiz dos fontes, com "/" (ex.: "telas/Home.kt"). */
        private fun relativeName(path: String): String = runCatching {
            srcDir.toRealPath().relativize(Path.of(path).toRealPath()).joinToString("/")
        }.getOrDefault(Path.of(path).name)

        private fun CompilerMessageSeverity.toSeverity(): Severity? = when {
            isError -> Severity.ERROR
            isWarning -> Severity.WARNING
            else -> null // logs/saída do compilador não interessam ao aluno
        }
    }

    private companion object {
        const val JVM_TARGET = "21"
    }
}
