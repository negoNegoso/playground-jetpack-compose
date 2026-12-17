package dev.playground.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * Medidas fixas do layout (alturas de barras, larguras de painéis, limites de diálogos).
 * Telas e componentes usam estes nomes em vez de números soltos, para o visual seguir
 * o catálogo do canvas de design. Painéis laterais só aparecem nas classes de largura
 * que comportam a medida (veja [AcademicBreakpoints]).
 */
object AcademicSizes {
    /** Barra superior dos dois apps. */
    val topBarHeight: Dp = 64.dp

    /** Quadrado da marca "{ }" na barra superior. */
    val brandMark: Dp = 32.dp

    /** Barra de abas do editor e botões do trilho de painéis recolhidos. */
    val tabBarHeight: Dp = 44.dp

    /** Traço que marca a aba ativa. */
    val tabIndicator: Dp = 2.dp

    /** Painel de arquivos do playground do aluno. */
    val filesPanelWidth: Dp = 260.dp

    /**
     * Largura de painel a partir da qual a ação do cabeçalho mostra o rótulo inteiro
     * (ex.: "Salvar como imagem" no Preview); abaixo, o [dev.playground.designsystem.components.PanelActionButton]
     * fica compacto, só com o ícone.
     */
    val panelActionLabelMinWidth: Dp = 420.dp

    /**
     * Largura de painel a partir da qual o cabeçalho ainda mostra a pílula de status ao lado das ações.
     * Abaixo, a pílula sai para o botão de recolher continuar visível (ex.: Preview em 360 dp).
     */
    val panelStatusMinWidth: Dp = 220.dp

    /** Painel de problemas do playground do aluno, aberto. */
    val problemsPanelHeight: Dp = 160.dp

    /** Painel lateral do professor (conexão, provas, semestres). */
    val teacherSidePanelWidth: Dp = 320.dp

    /** Coluna de código e problemas na tela de um aluno, no app do professor. */
    val studentDetailPanelWidth: Dp = 420.dp

    /** Largura mínima de um card de aluno na grade (as colunas se adaptam à janela). */
    val studentCardMinWidth: Dp = 280.dp

    /** Largura máxima de diálogos com formulário. */
    val dialogMaxWidth: Dp = 560.dp

    /** Altura máxima do conteúdo rolável de um diálogo. */
    val dialogContentMaxHeight: Dp = 480.dp

    /** Altura mínima de campos de texto com várias linhas (ex.: aviso para a turma). */
    val textAreaMinHeight: Dp = 120.dp

    /** Altura mínima da faixa de um anexo já escolhido (resumo do projeto com Trocar e Remover). */
    val attachmentRowMinHeight: Dp = 36.dp

    /** Altura mínima de uma aba do seletor de provas ([dev.playground.designsystem.components.ExamSwitcher]). */
    val examTabMinHeight: Dp = 36.dp

    /** Contorno da aba do seletor de provas. */
    val examTabBorder: Dp = 1.dp

    /** Ponto de "prova nova" na aba do seletor de provas. */
    val examTabNewDot: Dp = 8.dp

    /** Altura máxima da imagem do enunciado na tela da prova (o resto vê-se ampliando). */
    val statementImageMaxHeight: Dp = 320.dp

    /** Altura mínima da caixa de resposta da dissertativa. */
    val essayAnswerMinHeight: Dp = 200.dp

    /** Janela inicial do visualizador de imagem ampliada (redimensionável). */
    val imageViewerWindow: DpSize = DpSize(960.dp, 720.dp)

    /** Janela inicial da "Prévia da prova · como o aluno vê", no professor (redimensionável). */
    val examPreviewWindow: DpSize = DpSize(1440.dp, 900.dp)

    /** Coluna da conferência ao lado da prévia da prova, em janela larga. */
    val examCheckPanelWidth: Dp = 320.dp

    /** Larguras de janela do aluno que a prévia da prova simula: estreita, média e larga. */
    val studentPreviewWidths: List<Dp> = listOf(360.dp, 720.dp, 1280.dp)

    /** Janela inicial do playground do aluno. */
    val studentWindow: DpSize = DpSize(1440.dp, 860.dp)

    /** Janela inicial do Playground Professor. */
    val teacherWindow: DpSize = DpSize(1280.dp, 820.dp)
}
