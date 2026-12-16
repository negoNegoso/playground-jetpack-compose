package dev.playground.app.exam

import dev.playground.app.workspace.FileSystemWorkspaceRepository
import dev.playground.app.workspace.InMemoryWorkspaceRepository
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.student.ExamView
import dev.playground.engine.CompilationResult
import dev.playground.engine.EmbeddedKotlinCompiler
import dev.playground.engine.SourceFile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ExamWorkspaceTest {

    private val temp: Path = Files.createTempDirectory("exam-workspace")

    /** Prova 1: dissertativa, prática sem projeto e prática com o projeto `Login.kt`. */
    private val view = ExamView(
        examId = "p1",
        title = "Prova 1",
        questions = listOf(
            ExamQuestionInfo(ExamQuestionInfo.ESSAY, "Explique o estado.", emptyMap(), image = null),
            ExamQuestionInfo(ExamQuestionInfo.PRACTICAL, "Faça uma tela.", emptyMap(), image = null),
            ExamQuestionInfo(ExamQuestionInfo.PRACTICAL, "Arrume o login.", mapOf("Login.kt" to "fun Login() {}"), image = null),
        ),
        endsAtMillis = null,
        serverNowMillis = 0L,
        startedAtMillis = 0L,
        receivedAtMillis = 0L,
    )

    private fun TestScope.store(repository: dev.playground.app.workspace.WorkspaceRepository = InMemoryWorkspaceRepository()) =
        WorkspaceStore(repository, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

    private fun TestScope.settle() {
        advanceTimeBy(1_000)
        runCurrent()
    }

    @Test
    fun `open cria a pasta de respostas e uma pasta por questao pratica`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))

        val folders = exam.open(view)

        assertEquals(ExamFolders("p1", "prova-1", mapOf(2 to "prova-1-questao-2", 3 to "prova-1-questao-3"), essays = setOf(1)), folders)
        val files = workspace.snapshot.value.files
        assertEquals("", files["prova-1/questao-1.md"])
        assertEquals("fun Login() {}", files["prova-1-questao-3/Login.kt"])
        assertTrue("prova-1-questao-2/Main.kt" in files)
        assertFalse(files.keys.any { it.startsWith("prova-1/questao-2") || it.startsWith("prova-1/questao-3") })
        assertEquals("prova-1/questao-1.md", exam.answerPath(folders, 1))
    }

    @Test
    fun `pasta que ja existe ganha sufixo e nada do aluno e sobrescrito`() = runTest {
        val workspace = store(InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("Prova-1/Main.kt" to "do aluno"), setOf("Prova-1"))))
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))

        val folders = exam.open(view)

        assertEquals("prova-1-2", folders.answers)
        // As práticas seguem o nome da pasta de respostas: tudo da prova fica junto na árvore.
        assertEquals(mapOf(2 to "prova-1-2-questao-2", 3 to "prova-1-2-questao-3"), folders.projects)
        assertEquals("do aluno", workspace.snapshot.value.files["Prova-1/Main.kt"])
    }

    @Test
    fun `app reabre no meio da prova usa as mesmas pastas e a resposta volta`() = runTest {
        val root = temp.resolve("workspace")
        val storeFile = temp.resolve("dados/pastas.json")
        val before = store(FileSystemWorkspaceRepository(root))
        val first = ExamWorkspace(before, ExamFolderStore(storeFile))
        val folders = first.open(view)
        first.writeAnswer(folders, 1, "O estado guarda o valor entre recomposições.")
        before.updateFile("prova-1-questao-3/Login.kt", "fun Login() { /* do aluno */ }")
        before.flushAll()
        settle()

        // O app fechou e abriu de novo: tudo novo em memória, lido do disco.
        val after = store(FileSystemWorkspaceRepository(root))
        val reopened = ExamWorkspace(after, ExamFolderStore(storeFile))
        val again = reopened.open(view)
        settle()

        assertEquals(folders, again)
        assertEquals("O estado guarda o valor entre recomposições.", reopened.readAnswer(again, 1))
        assertEquals("fun Login() { /* do aluno */ }", after.snapshot.value.files["prova-1-questao-3/Login.kt"])
        // Nada recriado com sufixo: só as três pastas da prova.
        assertEquals(setOf("prova-1", "prova-1-questao-2", "prova-1-questao-3"), after.snapshot.value.folders)
    }

    /** Achado 3 da revisão final: o app reabre depois do fim e acha as pastas da prova sem abri-la de novo. */
    @Test
    fun `app reabre depois do fim e a entrega sai das pastas guardadas`() = runTest {
        val root = temp.resolve("workspace-fim")
        val storeFile = temp.resolve("dados/pastas-fim.json")
        val before = store(FileSystemWorkspaceRepository(root))
        val first = ExamWorkspace(before, ExamFolderStore(storeFile))
        val folders = first.open(view)
        first.writeAnswer(folders, 1, "Resposta guardada.")
        before.flushAll()
        settle()

        val after = store(FileSystemWorkspaceRepository(root))
        val reopened = ExamWorkspace(after, ExamFolderStore(storeFile))
        val saved = assertNotNull(reopened.saved("p1"))

        assertEquals(folders, saved)
        assertEquals("Resposta guardada.", reopened.delivery(saved)["questao-1.md"])
        assertNull(reopened.saved("outra"))
    }

    @Test
    fun `pasta guardada que sumiu do disco e criada de novo`() = runTest {
        val storeFile = temp.resolve("pastas.json")
        ExamFolderStore(storeFile).put(ExamFolders("p1", "prova-1", mapOf(2 to "prova-1-questao-2", 3 to "outra-pasta")))
        val workspace = store(InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("prova-1/questao-1.md" to "resposta"), setOf("prova-1"))))
        val exam = ExamWorkspace(workspace, ExamFolderStore(storeFile))

        val folders = exam.open(view)

        assertEquals("prova-1", folders.answers)
        assertEquals("resposta", exam.readAnswer(folders, 1))
        assertEquals("prova-1-questao-3", folders.projects[3])
        assertEquals("fun Login() {}", workspace.snapshot.value.files["prova-1-questao-3/Login.kt"])
        assertEquals(folders, ExamFolderStore(storeFile).get("p1"))
    }

    @Test
    fun `entrega leva questao-N md e questao-N com os arquivos do projeto`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))
        val folders = exam.open(view)
        exam.writeAnswer(folders, 1, "resposta")
        workspace.createFile("prova-1/rascunho.md", "fora da entrega")

        val delivery = exam.delivery(folders)

        assertEquals("resposta", delivery["questao-1.md"])
        assertEquals("fun Login() {}", delivery["questao-3/Login.kt"])
        assertTrue("questao-2/Main.kt" in delivery)
        assertEquals(setOf("questao-1.md", "questao-2/Main.kt", "questao-3/Login.kt"), delivery.keys)
    }

    @Test
    fun `resposta e cortada em 20 000 caracteres`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))
        val folders = exam.open(view)

        assertNull(exam.writeAnswer(folders, 1, "a".repeat(25_000)))

        assertEquals(20_000, exam.readAnswer(folders, 1).length)
    }

    @Test
    fun `writeAnswer avisa quando nao consegue gravar`() = runTest {
        // Mexeram nas pastas fora do app (a árvore não deixa): há uma pasta no lugar do arquivo da resposta.
        val workspace = store(InMemoryWorkspaceRepository(WorkspaceSnapshot(folders = setOf("prova-1", "prova-1/questao-1.md"))))
        val folderStore = ExamFolderStore(temp.resolve("pastas-conflito.json")).also { it.put(ExamFolders("p1", "prova-1", emptyMap())) }
        val exam = ExamWorkspace(workspace, folderStore)
        val folders = exam.open(view)

        val error = exam.writeAnswer(folders, 1, "resposta")

        assertEquals("Já existe um item com esse nome.", error)
    }

    @Test
    fun `writeAnswer em prova travada avisa e nao grava`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))
        val folders = exam.open(view)
        exam.lock(folders)

        assertNotNull(exam.writeAnswer(folders, 1, "depois do fim"))
        assertEquals("", exam.readAnswer(folders, 1))
    }

    @Test
    fun `pratica sem projeto ganha Main kt que compila`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))
        exam.open(view)
        val main = workspace.snapshot.value.files.getValue("prova-1-questao-2/Main.kt")

        assertTrue("@Composable fun Questao2() { Text(\"Questão 2\") }" in main, main)
        val result = runBlocking { EmbeddedKotlinCompiler().compile(listOf(SourceFile("Main.kt", main))) }
        assertIs<CompilationResult.Success>(result, result.diagnostics.joinToString("\n"))
    }

    @Test
    fun `lock trava todas as pastas da prova`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))
        val folders = exam.open(view)
        exam.writeAnswer(folders, 1, "antes")
        val main = workspace.snapshot.value.files.getValue("prova-1-questao-2/Main.kt")

        exam.lock(folders)
        exam.writeAnswer(folders, 1, "depois")
        workspace.updateFile("prova-1-questao-3/Login.kt", "mudou")
        workspace.updateFile("prova-1-questao-2/Main.kt", "mudou")

        assertEquals("antes", exam.readAnswer(folders, 1))
        assertEquals("fun Login() {}", workspace.snapshot.value.files["prova-1-questao-3/Login.kt"])
        assertEquals(main, workspace.snapshot.value.files["prova-1-questao-2/Main.kt"])
        assertTrue("Questao2" in main, main)
    }

    @Test
    fun `respostas abrem so para leitura no editor e o projeto nao`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas.json")))
        exam.open(view)

        assertTrue(workspace.isReadOnly("prova-1/questao-1.md"))
        assertFalse(workspace.isReadOnly("prova-1-questao-3/Login.kt"))
    }

    @Test
    fun `store com arquivo corrompido ou sem permissao nunca lanca`() {
        val corrupted = temp.resolve("corrompido.json").also { Files.writeString(it, "{ isso não é json") }
        assertNull(ExamFolderStore(corrupted).get("p1"))

        // Um arquivo no lugar da pasta: gravar falha, mas não lança.
        val blocker = temp.resolve("bloqueio").also { Files.writeString(it, "x") }
        val unwritable = ExamFolderStore(blocker.resolve("pastas.json"))
        val folders = ExamFolders("p1", "prova-1", mapOf(2 to "prova-1-questao-2"))
        unwritable.put(folders)
        assertNull(unwritable.get("p2"))
        // O disco recusou, mas a memória guarda: a prova segue com as mesmas pastas até o app fechar.
        assertEquals(folders, unwritable.get("p1"))
    }

    /** Achado 4 da revisão final: as pastas abertas pela prova ficam com a estrutura travada até o fim. */
    @Test
    fun `open trava a estrutura das pastas e das respostas da prova`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas-estrutura.json")))
        val folders = exam.open(view)

        assertNotNull(workspace.rename(folders.answers, "minhas-respostas"))
        assertNotNull(workspace.delete(exam.answerPath(folders, 1)))
        assertNotNull(workspace.delete(folders.projects.getValue(3)))
        settle()

        assertEquals(folders, exam.saved("p1"))
        assertTrue(exam.delivery(folders).keys.containsAll(listOf("questao-1.md", "questao-3/Login.kt")))
    }

    /** Achado 7 da revisão final: prova sem dissertativa não deixa uma pasta de respostas vazia no workspace. */
    @Test
    fun `prova sem dissertativa nao cria a pasta de respostas`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas-sem-dissertativa.json")))
        val onlyPractical = view.copy(questions = view.questions.filter { it.kind == ExamQuestionInfo.PRACTICAL })

        val folders = exam.open(onlyPractical)

        assertEquals(setOf("prova-1-questao-1", "prova-1-questao-2"), workspace.snapshot.value.folders)
        assertEquals(mapOf(1 to "prova-1-questao-1", 2 to "prova-1-questao-2"), folders.projects)
    }

    /** Achado 8 da revisão final: só vai o questao-N.md de uma dissertativa da prova. */
    @Test
    fun `entrega leva so as respostas das dissertativas da prova`() = runTest {
        val workspace = store()
        val exam = ExamWorkspace(workspace, ExamFolderStore(temp.resolve("pastas-so-dissertativas.json")))
        val folders = exam.open(view)
        exam.writeAnswer(folders, 1, "Resposta.")
        // O aluno criou outro questao-N.md na pasta de respostas (N não é dissertativa da prova).
        workspace.createFile("prova-1/questao-7.md", "não é questão")

        val delivery = exam.delivery(folders, drafts = mapOf(1 to "Resposta final.", 9 to "rascunho solto"))

        assertEquals("Resposta final.", delivery["questao-1.md"])
        assertFalse(delivery.keys.any { it == "questao-7.md" || it == "questao-9.md" }, "entrega: ${delivery.keys}")
    }
}
