package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme

/**
 * Corpo da questão dissertativa na tela da prova, abaixo das abas: o enunciado em cima (até
 * metade da altura, com rolagem própria) e [answer] no resto. Dentro de [answer], a caixa
 * ([EssayAnswerField] com `fillHeight`) usa `Modifier.weight(1f)` para esticar até o pé, com o
 * contador sempre à vista. O pai precisa dar uma altura fixa (ex.: `Modifier.weight(1f)`).
 * Usado pelo painel "Prova" do aluno e pela prévia "como o aluno vê" do professor.
 */
@Composable
fun EssayQuestionBody(
    statement: String,
    image: StatementImageUiState,
    onOpenImage: () -> Unit,
    modifier: Modifier = Modifier,
    answer: @Composable ColumnScope.() -> Unit,
) {
    val spacing = AcademicTheme.spacing
    BoxWithConstraints(modifier.fillMaxWidth().padding(spacing.stackMd)) {
        val statementMaxHeight = maxHeight * STATEMENT_MAX_SHARE
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.stackMd)) {
            Column(Modifier.heightIn(max = statementMaxHeight).verticalScroll(rememberScrollState())) {
                QuestionStatement(statement, image, onOpenImage)
            }
            answer()
        }
    }
}

/**
 * Corpo da questão prática na tela da prova, abaixo das abas: enunciado e, abaixo, [project]
 * (o botão que abre o projeto no aluno; a lista de arquivos na prévia do professor), tudo numa
 * rolagem só. Usado pelo painel "Prova" do aluno e pela prévia "como o aluno vê" do professor.
 */
@Composable
fun PracticalQuestionBody(
    statement: String,
    image: StatementImageUiState,
    onOpenImage: () -> Unit,
    modifier: Modifier = Modifier,
    project: @Composable ColumnScope.() -> Unit,
) {
    val spacing = AcademicTheme.spacing
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(spacing.stackMd),
        verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
    ) {
        QuestionStatement(statement, image, onOpenImage)
        project()
    }
}

/** Fração da altura do corpo que o enunciado da dissertativa pode ocupar; o resto é da caixa. */
private const val STATEMENT_MAX_SHARE = 0.5f
