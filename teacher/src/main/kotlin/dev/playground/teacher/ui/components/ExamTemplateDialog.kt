package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.semantics.Role
import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.components.PanelHeader
import dev.playground.designsystem.components.PlaygroundDialog
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.QuestionEditorActions
import dev.playground.designsystem.components.QuestionEditorCard
import dev.playground.designsystem.components.QuestionEditorUiState
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.teacher.assignment.AssignmentLoader
import dev.playground.teacher.assignment.ExamFilePicker
import dev.playground.teacher.presentation.ExamEditorState
import dev.playground.teacher.presentation.ImageThumbnails
import dev.playground.teacher.presentation.ProjectDraft
import dev.playground.teacher.presentation.QuestionDraft
import dev.playground.teacher.presentation.QuestionKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path

/**
 * "Nova prova" (quando [initial] não tem id) e "Editar prova" numa janela própria e redimensionável.
 * [onSave] recebe o estado pronto para salvar; quem chama fecha a janela quando a prova for salva.
 * [saving]: há um salvamento em andamento ("Salvar prova" fica desligado).
 */
@Composable
fun ExamTemplateDialog(
    initial: ExamEditorState,
    picker: ExamFilePicker,
    onSave: (ExamEditorState) -> Unit,
    onDismiss: () -> Unit,
    saving: Boolean = false,
) {
    PlaygroundDialog(
        title = if (initial.id == null) "Nova prova" else "Editar prova",
        onDismiss = onDismiss,
        width = DIALOG_WIDTH,
        height = DIALOG_HEIGHT,
        resizable = true,
    ) {
        ExamTemplateEditor(initial, picker, onSave, onDismiss, Modifier.weight(1f), saving)
    }
}

/**
 * Conteúdo do editor de prova: coluna "Dados da prova" + "Composição" e, ao lado, um [QuestionEditorCard] por
 * questão com "+ Dissertativa" / "+ Prática". Abaixo de [AcademicBreakpoints.CompactMax] tudo vira uma coluna.
 * Embaixo, os problemas que impedem salvar e os botões "Cancelar" / "Salvar prova".
 * Imagem e projeto vêm de [picker]. Com [saving] o botão "Salvar prova" fica desligado e cliques são ignorados.
 */
@Composable
fun ExamTemplateEditor(
    initial: ExamEditorState,
    picker: ExamFilePicker,
    onSave: (ExamEditorState) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    saving: Boolean = false,
) {
    var state by remember(initial) { mutableStateOf(initial) }
    // Erro de leitura do projeto por questão (chave da questão -> mensagem).
    var projectErrors by remember(initial) { mutableStateOf<Map<String, String>>(emptyMap()) }
    val update: (ExamEditorState) -> Unit = { next ->
        state = next
        val keys = next.questions.map { it.key }.toSet()
        // Erro de projeto some com a questão, ou quando o projeto dela é removido.
        projectErrors = projectErrors.filterKeys { it in keys }
    }
    val removeProject: (String) -> Unit = { key ->
        update(state.edit(key) { it.copy(project = null) })
        projectErrors = projectErrors - key
    }
    val scope = rememberCoroutineScope()
    // A escolha da pasta/arquivo é na thread da tela; a leitura do disco roda fora dela.
    val pickProject: (String) -> Unit = { key ->
        picker.pickProjectFolder()?.let { folder ->
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { ProjectDraft(folder.fileName.toString(), AssignmentLoader.load(folder).files) } }
                    .onSuccess { project ->
                        state = state.edit(key) { it.copy(project = project) }
                        projectErrors = projectErrors - key
                    }
                    .onFailure { projectErrors = projectErrors + (key to "Não foi possível ler o projeto: ${it.message}") }
            }
        }
    }
    val pickImage: (String) -> Unit = { key ->
        picker.pickImage()?.let { path ->
            scope.launch {
                val attached = withContext(Dispatchers.IO) { attachImageFile(state, key, path) }.questions.firstOrNull { it.key == key }
                // Aplica só o resultado da imagem sobre o estado de agora, para não perder o que foi digitado nesse meio-tempo.
                if (attached != null) state = state.edit(key) { it.copy(image = attached.image, imageError = attached.imageError) }
            }
        }
    }
    val spacing = AcademicTheme.spacing

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.stackSm)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val questions: @Composable ColumnScope.() -> Unit = { QuestionList(state, update, pickImage, pickProject, removeProject) }
            if (maxWidth <= AcademicBreakpoints.CompactMax) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
                ) {
                    ExamDataCard(state, update)
                    CompositionCard(state)
                    questions()
                }
            } else {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(spacing.gutter)) {
                    Column(
                        Modifier.width(AcademicSizes.teacherSidePanelWidth).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
                    ) {
                        ExamDataCard(state, update)
                        CompositionCard(state)
                    }
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
                        content = questions,
                    )
                }
            }
        }
        val projectProblems = state.questions.withIndex().mapNotNull { (index, q) ->
            projectErrors[q.key]?.let { "Questão ${index + 1}: $it" }
        }
        val problems = state.errors + projectProblems
        // Erro de leitura só bloqueia salvar quando a questão ficou sem projeto; se manteve o anterior, só avisa.
        val projectBlocked = state.questions.any { it.project == null && it.key in projectErrors }
        if (problems.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = AcademicSizes.problemsPanelHeight).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.stackXs),
            ) {
                problems.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.stackSm, Alignment.End)) {
            SecondaryButton(onClick = onCancel) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
            PrimaryButton(onClick = { if (!saving) onSave(state) }, enabled = state.canSave && !projectBlocked && !saving) {
                Text("Salvar prova", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Cartão "Dados da prova": nome e duração (com horário e minutos, ou sem horário). */
@Composable
private fun ExamDataCard(state: ExamEditorState, update: (ExamEditorState) -> Unit) {
    PanelCard(Modifier.fillMaxWidth()) {
        PanelHeader("Dados da prova")
        Column(
            Modifier.padding(AcademicTheme.spacing.stackMd),
            verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        ) {
            TextField(
                value = state.title,
                onValueChange = { update(state.copy(title = it.take(TITLE_MAX_CHARS))) },
                label = { Text("Nome da prova") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Duração", style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.text)
            DurationOption("Com horário", selected = state.timed) {
                update(state.copy(timed = true, minutesText = state.minutesText.ifBlank { DEFAULT_MINUTES }))
            }
            DurationOption("Sem horário", selected = !state.timed) { update(state.copy(timed = false)) }
            if (state.timed) {
                TextField(
                    value = state.minutesText,
                    onValueChange = { text -> update(state.copy(minutesText = text.filter(Char::isDigit).take(3))) },
                    label = { Text("Duração em minutos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DurationOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = AcademicTheme.colors.text)
    }
}

/** Cartão "Composição": contagem por tipo, a regra e o tamanho da prova. */
@Composable
private fun CompositionCard(state: ExamEditorState) {
    PanelCard(Modifier.fillMaxWidth()) {
        PanelHeader("Composição")
        Column(
            Modifier.padding(AcademicTheme.spacing.stackMd),
            verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs),
        ) {
            Text(state.compositionText, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.text)
            Text(
                "Toda prova precisa de 1 ou 2 de cada tipo.",
                style = MaterialTheme.typography.bodySmall,
                color = AcademicTheme.colors.textMuted,
            )
            Text(state.sizeText, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
        }
    }
}

/** Um [QuestionEditorCard] por questão e os botões de acrescentar (somem quando o tipo chega ao limite). */
@Composable
private fun QuestionList(
    state: ExamEditorState,
    update: (ExamEditorState) -> Unit,
    pickImage: (String) -> Unit,
    pickProject: (String) -> Unit,
    removeProject: (String) -> Unit,
) {
    state.questions.forEachIndexed { index, question ->
        val thumbnail by produceState<ImageBitmap?>(null, question.image?.bytes) {
            val bytes = question.image?.bytes
            value = if (bytes == null) null else withContext(Dispatchers.IO) { decode(bytes) }
        }
        QuestionEditorCard(
            state = question.toUiState(index, state.questions.size, thumbnail),
            actions = QuestionEditorActions(
                onStatementChange = { text -> update(state.edit(question.key) { it.copy(statement = text) }) },
                onPickImage = { pickImage(question.key) },
                onRemoveImage = { update(state.removeImage(question.key)) },
                onPickProject = { pickProject(question.key) },
                onRemoveProject = { removeProject(question.key) },
                onMoveUp = { update(state.move(question.key, -1)) },
                onMoveDown = { update(state.move(question.key, 1)) },
                onRemove = { update(state.remove(question.key)) },
            ),
        )
    }
    if (state.canAddEssay || state.canAddPractical) {
        Row(horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
            if (state.canAddEssay) {
                SecondaryButton(onClick = { update(state.addQuestion(QuestionKind.ESSAY)) }) {
                    Text("+ Dissertativa", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (state.canAddPractical) {
                SecondaryButton(onClick = { update(state.addQuestion(QuestionKind.PRACTICAL)) }) {
                    Text("+ Prática", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun QuestionDraft.toUiState(index: Int, count: Int, thumbnail: ImageBitmap?) = QuestionEditorUiState(
    number = index + 1,
    kindLabel = if (kind == QuestionKind.PRACTICAL) "Prática" else "Dissertativa",
    isPractical = kind == QuestionKind.PRACTICAL,
    statement = statement,
    image = thumbnail,
    imageCaption = image?.let { "${it.name} · ${it.sizeText}" },
    imageError = imageError,
    projectSummary = project?.summary,
    canMoveUp = index > 0,
    canMoveDown = index < count - 1,
)

/**
 * Lê a imagem de [path] (só até o limite das regras mais um byte, sem carregar arquivo enorme) e a anexa à
 * questão [key]; as regras de [ExamImageRules] decidem se entra. Falha de leitura vira `imageError`.
 */
private fun attachImageFile(state: ExamEditorState, key: String, path: Path): ExamEditorState {
    val read = runCatching {
        // Tamanho real pelo disco; só o começo é lido (um byte além do limite basta para as regras recusarem).
        Files.size(path) to Files.newInputStream(path).use { it.readNBytes(ExamImageRules.MAX_BYTES + 1) }
    }.getOrElse { return state.edit(key) { q -> q.copy(imageError = "Não foi possível ler a imagem.") } }
    return state.attachImage(key, path.fileName.toString(), read.second, read.first)
}

/** Miniatura subamostrada (~128 px); chame fora da thread da tela. */
private fun decode(bytes: ByteArray): ImageBitmap? = ImageThumbnails.decode(bytes)?.toComposeImageBitmap()

private const val DIALOG_WIDTH = 1100
private const val DIALOG_HEIGHT = 760
private const val TITLE_MAX_CHARS = 120
private const val DEFAULT_MINUTES = "60"
