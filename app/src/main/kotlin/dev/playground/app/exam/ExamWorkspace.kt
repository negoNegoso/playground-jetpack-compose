package dev.playground.app.exam

import dev.playground.app.workspace.LOCKED_MESSAGE
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.classroom.student.ExamView

/**
 * Pastas da prova no workspace do aluno. Cada pasta de 1º nível é um projeto que compila sozinho, então:
 * - `<prova>/` guarda as respostas dissertativas (`questao-N.md`), que o editor mostra só para leitura;
 * - `<prova>-questao-N/` é o projeto de cada questão prática N, com o mesmo nome da pasta de respostas
 *   (se as respostas ficaram em `prova-1-2/`, as práticas ficam em `prova-1-2-questao-N/`).
 *
 * As pastas ficam guardadas em [store]: o app que fecha e reabre no meio da prova volta às mesmas pastas,
 * sem criar `-2`, e o que o aluno já fez vale mais que o projeto original do professor.
 */
class ExamWorkspace(private val workspace: WorkspaceStore, private val store: ExamFolderStore) {

    /**
     * Abre as pastas da prova: reaproveita as guardadas que ainda existem e cria as que faltam. As pastas e as
     * respostas ficam com a estrutura travada ([WorkspaceStore.protectStructure]) até o fim da prova.
     */
    fun open(view: ExamView): ExamFolders {
        val saved = store.get(view.examId)
        val essays = view.questions.indices.filter { view.questions[it].kind == ExamQuestionInfo.ESSAY }.map { it + 1 }.toSet()
        val answers = saved?.answers?.takeIf(::folderExists) ?: newFolder(WorkspacePaths.slugOf(view.title))
        // Sem dissertativa, a pasta de respostas não é criada: o nome dela só serve de base para as práticas.
        if (essays.isNotEmpty() && !folderExists(answers)) workspace.createFolder(answers)
        essays.map { answerPath(answers, it) }.filter { it !in workspace.snapshot.value.files }.forEach { workspace.createFile(it, "") }
        val projects = view.questions.withIndex()
            .filter { it.value.kind == ExamQuestionInfo.PRACTICAL }
            .associate { (index, question) -> index + 1 to projectFolder(saved, answers, index + 1, question) }
        if (essays.isNotEmpty()) workspace.markReadOnlyInEditor(answers)
        // Renomear ou apagar pela árvore tiraria a questão da entrega: a estrutura fica travada até o fim.
        val answerFolder = listOf(answers).filter { essays.isNotEmpty() }
        workspace.protectStructure(answerFolder + projects.values + essays.map { answerPath(answers, it) })
        return ExamFolders(view.examId, answers, projects, essays).also(store::put)
    }

    /** Pastas guardadas da prova [examId] (o app fechou e reabriu), ou nulo se ela nunca abriu aqui. */
    fun saved(examId: String): ExamFolders? = store.get(examId)

    /** Arquivo da resposta da questão dissertativa [number]: `<respostas>/questao-N.md`. */
    fun answerPath(folders: ExamFolders, number: Int): String = answerPath(folders.answers, number)

    /** Resposta gravada da questão [number]; vazia se ainda não há. */
    fun readAnswer(folders: ExamFolders, number: Int): String = workspace.snapshot.value.files[answerPath(folders, number)].orEmpty()

    /**
     * Grava a resposta da questão [number], cortada em [ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS].
     * Devolve null se gravou na memória (o disco vem logo depois, pelo [WorkspaceStore]) ou a mensagem do
     * motivo de não ter gravado (ex.: prova travada, um item com o mesmo nome no lugar do arquivo).
     */
    fun writeAnswer(folders: ExamFolders, number: Int, text: String): String? {
        val path = answerPath(folders, number)
        val answer = text.take(ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS)
        if (path !in workspace.snapshot.value.files) return workspace.createFile(path, answer)
        workspace.updateFile(path, answer)
        // updateFile não diz nada quando recusa (pasta travada): confere na memória.
        return if (workspace.snapshot.value.files[path] == answer) null else LOCKED_MESSAGE
    }

    /**
     * Arquivo que o painel da prova abre para a prática [number]: o primeiro `.kt` da pasta (em ordem
     * alfabética), ou o primeiro arquivo se não houver `.kt`. Nulo se a pasta está vazia ou não é prática.
     */
    fun entryFile(folders: ExamFolders, number: Int): String? {
        val files = projectFiles(folders, number)?.keys?.sorted() ?: return null
        val relative = files.firstOrNull(WorkspacePaths::isKotlinFile) ?: files.firstOrNull() ?: return null
        return WorkspacePaths.join(folders.projects.getValue(number), relative)
    }

    /** Se o aluno mexeu no projeto da prática [number] ([question]): os arquivos não são mais os do início. */
    fun practicalChanged(folders: ExamFolders, number: Int, question: ExamQuestionInfo): Boolean {
        val current = projectFiles(folders, number) ?: return false
        return current != initialProject(number, question)
    }

    /** Arquivos do projeto da prática [number], com caminhos relativos à pasta; nulo se não é prática. */
    private fun projectFiles(folders: ExamFolders, number: Int): Map<String, String>? {
        val folder = folders.projects[number] ?: return null
        return workspace.snapshot.value.files
            .filterKeys { WorkspacePaths.isSameOrInside(it, folder) && it != folder }
            .mapKeys { (path, _) -> path.removePrefix(folder + WorkspacePaths.SEPARATOR) }
    }

    /**
     * Arquivos que vão para o professor: `questao-N.md` de cada dissertativa da prova ([ExamFolders.essays]) e
     * `questao-N/<arquivo>` de cada projeto. Outros arquivos da pasta de respostas ficam de fora.
     *
     * [drafts] (número da questão → texto) é o que o aluno digitou e ainda não foi gravado: vale mais que
     * o `questao-N.md` do disco, para a entrega não perder os últimos 500 ms de digitação.
     */
    fun delivery(folders: ExamFolders, drafts: Map<Int, String> = emptyMap()): Map<String, String> {
        val files = workspace.snapshot.value.files
        val answers = files.mapNotNull { (path, content) ->
            val name = path.removePrefix(folders.answers + WorkspacePaths.SEPARATOR).takeIf { it != path } ?: return@mapNotNull null
            val number = ANSWER_FILE.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            if (number !in folders.essays) return@mapNotNull null
            name to content.take(ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS)
        }
        val projects = folders.projects.keys.flatMap { number ->
            projectFiles(folders, number).orEmpty().map { (path, content) -> "questao-$number/$path" to content }
        }
        val typed = drafts.filterKeys { it in folders.essays }.map { (number, text) ->
            "questao-$number.md" to text.take(ExamQuestionRules.MAX_ESSAY_ANSWER_CHARS)
        }
        return (answers + typed + projects).toMap().toSortedMap()
    }

    /** Prova terminou: todas as pastas dela ficam só para leitura. */
    fun lock(folders: ExamFolders) = workspace.lockFolders(listOf(folders.answers) + folders.projects.values)

    private fun projectFolder(saved: ExamFolders?, answers: String, number: Int, question: ExamQuestionInfo): String {
        saved?.projects?.get(number)?.takeIf(::folderExists)?.let { return it }
        val folder = newFolder("$answers-questao-$number")
        val files = initialProject(number, question)
        files.forEach { (path, content) -> workspace.createFile(WorkspacePaths.join(folder, path), content) }
        return folder
    }

    /** Projeto com que a prática começa: o do professor, ou um `Main.kt` mínimo. */
    private fun initialProject(number: Int, question: ExamQuestionInfo): Map<String, String> =
        question.project.ifEmpty { mapOf(DEFAULT_FILE to defaultMain(number)) }

    private fun folderExists(folder: String): Boolean = workspace.snapshot.value.isFolder(folder)

    private fun newFolder(baseName: String): String = workspace.snapshot.value.freeTopLevelName(baseName)

    private fun answerPath(answers: String, number: Int) = WorkspacePaths.join(answers, "questao-$number.md")

    private companion object {
        val ANSWER_FILE = Regex("questao-(\\d+)\\.md")
        const val DEFAULT_FILE = "Main.kt"

        /** Ponto de partida da prática sem projeto: compila e mostra o número da questão. */
        fun defaultMain(number: Int) =
            """
            |import androidx.compose.material3.Text
            |import androidx.compose.runtime.Composable
            |
            |@Composable fun Questao$number() { Text("Questão $number") }
            |
            """.trimMargin()
    }
}
